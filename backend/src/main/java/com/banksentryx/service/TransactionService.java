package com.banksentryx.service;

import com.banksentryx.domain.Connector;
import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.dto.Dtos;
import com.banksentryx.repository.ConnectorRepository;
import com.banksentryx.repository.SecurityEventRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class TransactionService {

    private static final List<String> EVENT_TYPES = List.of(
            "financial.transaction", "payment.qr", "payment.card", "aml.transfer");
    private static final String[] CUSTOMERS = {"กิตติพงษ์ สุขใจ", "ธนพร ศรีทอง", "ปวีณา วัฒนกุล", "ณัฐพล ใจดี", "อรทัย พูนผล"};
    private static final String[] MERCHANTS = {"ร้านสยามมาร์เก็ต", "บางกอกอิเล็กทรอนิกส์", "ร้านอาหารริมคลอง", "ศูนย์บริการสุขภาพ", "เดินทางไทย"};
    private static final String[] CHANNELS = {"mobile", "web", "qr", "branch", "atm"};

    private final SecurityEventRepository events;
    private final SecurityEventService eventService;
    private final ConnectorRepository connectors;
    public TransactionService(SecurityEventRepository events, SecurityEventService eventService,
                              ConnectorRepository connectors) {
        this.events = events;
        this.eventService = eventService;
        this.connectors = connectors;
    }

    public Dtos.PageResponse<Dtos.TransactionDto> list(int page, int size, Instant from, Instant to,
                                                        String status, String query) {
        Long tenantId = TenantContext.requireTenantId();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        String normalizedStatus = status == null || status.isBlank() ? "" : status.trim().toLowerCase(Locale.ROOT);
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        List<Dtos.TransactionDto> filtered = events
                .findByTenantIdAndEventTypeInOrderByEventTimeDesc(tenantId, EVENT_TYPES)
                .stream()
                .map(this::toTransactionDto)
                .filter(t -> from == null || !t.eventTime().isBefore(from))
                .filter(t -> to == null || !t.eventTime().isAfter(to))
                .filter(t -> normalizedStatus.isEmpty() || t.status().equalsIgnoreCase(normalizedStatus))
                .filter(t -> normalizedQuery.isEmpty() || searchable(t).contains(normalizedQuery))
                .toList();

        int start = Math.min(safePage * safeSize, filtered.size());
        int end = Math.min(start + safeSize, filtered.size());
        int totalPages = filtered.isEmpty() ? 0 : (int) Math.ceil(filtered.size() / (double) safeSize);
        return new Dtos.PageResponse<>(filtered.subList(start, end),
                new Dtos.PageMeta(filtered.size(), safePage, safeSize, totalPages));
    }

    @Transactional
    public List<Dtos.TransactionDto> simulate(Dtos.TransactionSimulationRequest request) {
        Long tenantId = TenantContext.requireTenantId();
        return simulateForTenant(tenantId, request.connectorId(), request.count(), request.scenario(), request.eventTime());
    }

    @Transactional
    public List<Dtos.TransactionDto> simulateForTenant(Long tenantId, Long connectorId, Integer count,
                                                        String scenario, Instant eventTime) {
        int number = count == null ? 10 : Math.max(1, Math.min(count, 100));
        String profile = scenario == null || scenario.isBlank() ? "MIXED" : scenario.toUpperCase(Locale.ROOT);
        if (!List.of("MIXED", "HIGH_VALUE", "SUSPICIOUS", "FAILED").contains(profile)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "รูปแบบจำลองธุรกรรมไม่ถูกต้อง");
        }

        Connector connector = null;
        if (connectorId != null) {
            connector = connectors.findById(connectorId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบตัวเชื่อมต่อ"));
            if (!tenantId.equals(connector.getTenantId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่มีสิทธิ์ใช้ตัวเชื่อมต่อนี้");
            }
        }

        Instant baseTime = eventTime == null ? Instant.now() : eventTime;
        String source = connector == null ? "Mobile Banking" : connector.getName();
        List<Dtos.TransactionDto> created = new ArrayList<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < number; i++) {
            String transactionId = "TXN-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT)
                    + "-" + String.format("%04d", random.nextInt(10_000));
            boolean highValue = "HIGH_VALUE".equals(profile) || ("MIXED".equals(profile) && i % 5 == 0);
            boolean suspicious = "SUSPICIOUS".equals(profile) || ("MIXED".equals(profile) && i % 7 == 3);
            boolean failed = "FAILED".equals(profile) || ("MIXED".equals(profile) && i % 9 == 6);
            long amountValue = highValue ? random.nextLong(205_000, 1_200_000)
                    : random.nextLong(250, 88_000);
            String transactionStatus = failed ? "failed" : suspicious ? "review" : (i % 6 == 0 ? "pending" : "completed");
            String ip = suspicious ? "203.0.113.66" : "10.24." + random.nextInt(1, 20) + "." + random.nextInt(10, 240);
            String fromAccount = "•••• " + String.format("%04d", random.nextInt(10_000));
            String toAccount = "•••• " + String.format("%04d", random.nextInt(10_000));
            String channel = CHANNELS[random.nextInt(CHANNELS.length)];
            String customer = CUSTOMERS[random.nextInt(CUSTOMERS.length)];
            String merchant = MERCHANTS[random.nextInt(MERCHANTS.length)];
            double anomaly = suspicious ? 0.97 : failed ? 0.72 : highValue ? 0.68 : random.nextDouble(0.02, 0.3);

            Map<String, Object> attributes = new HashMap<>();
            attributes.put("transactionId", transactionId);
            attributes.put("amount", amountValue);
            attributes.put("currency", "THB");
            attributes.put("transactionStatus", transactionStatus);
            attributes.put("channel", channel);
            attributes.put("fromAccount", fromAccount);
            attributes.put("toAccount", toAccount);
            attributes.put("customerName", customer);
            attributes.put("merchant", merchant);
            attributes.put("anomalyScore", anomaly);
            attributes.put("scenario", profile);
            attributes.put("ip", ip);

            List<Map<String, Object>> entities = List.of(
                    Map.of("type", "ip", "reference", ip),
                    Map.of("type", "account", "reference", fromAccount),
                    Map.of("type", "account", "reference", toAccount));
            Instant timestamp = baseTime.minusSeconds((long) (number - i - 1) * 60L);
            Dtos.EventDto event = eventService.ingestInternal(tenantId,
                    new Dtos.EventIngestRequest("financial.transaction", source,
                            connector == null ? null : connector.getId(), timestamp, entities, attributes,
                            "txn-flow-" + transactionId, null));
            created.add(toTransactionDto(event));
        }
        return created;
    }

    @Transactional
    public int seedDemoTransactions(Long tenantId) {
        long existing = events.findByTenantIdAndEventTypeInOrderByEventTimeDesc(tenantId, EVENT_TYPES).size();
        if (existing > 0) return 0;
        List<Connector> available = connectors.findByTenantId(tenantId);
        Long connectorId = available.stream().filter(c -> "BANKING".equals(c.getType())).map(Connector::getId).findFirst().orElse(null);
        return simulateForTenant(tenantId, connectorId, 12, "MIXED", Instant.now()).size();
    }

    public Dtos.TransactionDto toTransactionDto(SecurityEvent event) {
        Map<String, Object> attrs = event.getAttributesJson() == null ? Map.of()
                : JsonUtil.fromJson(event.getAttributesJson(), Map.class);
        if (attrs == null) attrs = Map.of();
        List<String> riskEvidence = event.getRiskEvidenceJson() == null ? List.of() : JsonUtil.fromJson(event.getRiskEvidenceJson(), List.class);
        return toTransactionDto(new Dtos.EventDto(event.getId(), event.getEventId(), event.getEventType(),
                event.getSourceSystem(), event.getConnectorId(), event.getEventTime(), event.getIngestionTime(),
                List.of(), attrs, event.getRiskScore(), event.getRiskLevel(), event.getRiskConfidence(),
                riskEvidence == null ? List.of() : riskEvidence, event.getProcessed(),
                event.getTraceId(), event.getSchemaVersion(), event.getCreatedAt()));
    }

    private Dtos.TransactionDto toTransactionDto(Dtos.EventDto event) {
        Map<String, Object> attrs = event.attributes() == null ? Map.of() : event.attributes();
        BigDecimal amount = decimal(attrs.get("amount"));
        return new Dtos.TransactionDto(
                event.id(), string(attrs.getOrDefault("transactionId", event.eventId())), event.sourceSystem(),
                event.connectorId(), amount, string(attrs.getOrDefault("currency", "THB")),
                string(attrs.getOrDefault("transactionStatus", "completed")),
                string(attrs.getOrDefault("channel", "ไม่ระบุ")),
                string(attrs.getOrDefault("fromAccount", "บัญชีต้นทาง")),
                string(attrs.getOrDefault("toAccount", "บัญชีปลายทาง")),
                string(attrs.getOrDefault("customerName", "ไม่ระบุ")),
                string(attrs.getOrDefault("merchant", "ไม่ระบุ")),
                event.riskScore(), event.riskLevel(), event.riskConfidence(), event.riskEvidence(), event.eventTime(), event.processed());
    }

    private String searchable(Dtos.TransactionDto txn) {
        return String.join(" ", txn.transactionId(), txn.sourceSystem(), txn.status(), txn.channel(),
                txn.fromAccount(), txn.toAccount(), txn.customerName(), txn.merchant()).toLowerCase(Locale.ROOT);
    }

    private static String string(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static BigDecimal decimal(Object value) {
        try { return value == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(value)); }
        catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }
}
