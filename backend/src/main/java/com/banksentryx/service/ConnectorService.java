package com.banksentryx.service;

import com.banksentryx.domain.Connector;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.ConnectorRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.time.Instant;
import java.util.ArrayList;
import java.net.URI;
import java.net.InetAddress;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class ConnectorService {

    private final ConnectorRepository repo;
    private final AuditLogger audit;
    private final TransactionService transactions;

    public ConnectorService(ConnectorRepository repo, AuditLogger audit, TransactionService transactions) {
        this.repo = repo;
        this.audit = audit;
        this.transactions = transactions;
    }

    public List<Dtos.ConnectorDto> list() {
        Long tid = TenantContext.requireTenantId();
        return repo.findByTenantId(tid).stream().map(this::toDto).toList();
    }

    public Dtos.ConnectorDto get(Long id) {
        return toDto(findOwned(id));
    }

    @Transactional
    public Dtos.ConnectorDto create(Dtos.ConnectorRequest req) {
        Long tid = TenantContext.requireTenantId();
        Connector c = Connector.builder()
                .tenantId(tid)
                .name(req.name())
                .type(req.type())
                .status(req.status() == null ? "ACTIVE" : req.status())
                .configJson(req.config() == null ? "{}" : JsonUtil.toJson(req.config()))
                .build();
        c = repo.save(c);
        audit.log(TenantContext.actorName(), "CONNECTOR_CREATE", "connector", String.valueOf(c.getId()),
                java.util.Map.of("name", c.getName(), "type", c.getType()));
        return toDto(c);
    }

    @Transactional
    public Dtos.ConnectorDto update(Long id, Dtos.ConnectorRequest req) {
        Connector c = findOwned(id);
        if (req.name() != null) c.setName(req.name());
        if (req.type() != null) c.setType(req.type());
        if (req.status() != null) c.setStatus(req.status());
        if (req.config() != null) c.setConfigJson(JsonUtil.toJson(req.config()));
        c = repo.save(c);
        audit.log(TenantContext.actorName(), "CONNECTOR_UPDATE", "connector", String.valueOf(c.getId()),
                java.util.Map.of("name", c.getName()));
        return toDto(c);
    }

    @Transactional
    public Dtos.ConnectorDto toggle(Long id, boolean enabled) {
        Connector c = findOwned(id);
        c.setStatus(enabled ? "ACTIVE" : "INACTIVE");
        c = repo.save(c);
        audit.log(TenantContext.actorName(), "CONNECTOR_TOGGLE", "connector", String.valueOf(c.getId()),
                java.util.Map.of("enabled", enabled));
        return toDto(c);
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(findOwned(id));
        audit.log(TenantContext.actorName(), "CONNECTOR_DELETE", "connector", String.valueOf(id), java.util.Map.of());
    }

    @Transactional
    public Dtos.ConnectorTestResult test(Long id) {
        Connector c = findOwned(id);
        long started = System.nanoTime();
        Instant checkedAt = Instant.now();
        List<Dtos.ConnectorTestStep> steps = new ArrayList<>();
        Map<String, Object> config = readConfig(c);
        String endpoint = firstValue(config, "healthCheckUrl", "endpoint", "rpc", "url");
        boolean liveCheck = "LIVE_HTTP".equalsIgnoreCase(firstValue(config, "connectionMode"));
        boolean ready = "ACTIVE".equalsIgnoreCase(c.getStatus()) && !endpoint.isBlank();

        steps.add(new Dtos.ConnectorTestStep("ตรวจสอบการตั้งค่า",
                endpoint.isBlank() ? "FAILED" : "SUCCESS",
                endpoint.isBlank() ? "ยังไม่ได้ระบุปลายทางการเชื่อมต่อ" : "พบปลายทาง " + endpoint,
                elapsedMs(started)));
        if (!"ACTIVE".equalsIgnoreCase(c.getStatus())) {
            steps.add(new Dtos.ConnectorTestStep("ตรวจสอบสถานะตัวเชื่อมต่อ", "FAILED",
                    "ตัวเชื่อมต่อถูกปิดใช้งานอยู่", 1));
            ready = false;
        } else {
            steps.add(new Dtos.ConnectorTestStep("ตรวจสอบสถานะตัวเชื่อมต่อ", "SUCCESS",
                    "ตัวเชื่อมต่อเปิดใช้งานอยู่", 1));
        }

        List<Dtos.TransactionDto> received = List.of();
        String resultStatus;
        String message;
        if (ready && liveCheck) {
            try {
                int responseCode = checkHttpsEndpoint(endpoint);
                boolean healthy = responseCode >= 200 && responseCode < 300;
                steps.add(new Dtos.ConnectorTestStep("ตรวจสอบการเชื่อมต่อ HTTPS", healthy ? "SUCCESS" : "FAILED",
                        "ปลายทางตอบกลับ HTTP " + responseCode, Math.max(1, elapsedMs(started))));
                steps.add(new Dtos.ConnectorTestStep("อ่านข้อมูลธุรกรรม", "SKIPPED",
                        "ตรวจเฉพาะสถานะปลายทาง ยังไม่ได้กำหนดตัวอ่านข้อมูลและการรับรองตัวตน", 0));
                resultStatus = healthy ? "SUCCESS" : "FAILED";
                message = healthy
                        ? "ตรวจปลายทางจริงผ่าน — ได้รับ HTTP " + responseCode + " (การตรวจนี้ยังไม่ได้ดึงข้อมูลธุรกรรม)"
                        : "ปลายทางตอบกลับ HTTP " + responseCode + " กรุณาตรวจสอบ endpoint";
            } catch (Exception error) {
                steps.add(new Dtos.ConnectorTestStep("ตรวจสอบการเชื่อมต่อ HTTPS", "FAILED",
                        safeError(error), Math.max(1, elapsedMs(started))));
                steps.add(new Dtos.ConnectorTestStep("อ่านข้อมูลธุรกรรม", "SKIPPED", "ยังไม่ได้เชื่อมต่อ", 0));
                resultStatus = "FAILED";
                message = "ตรวจปลายทางจริงไม่สำเร็จ — " + safeError(error);
            }
        } else if (ready) {
            steps.add(new Dtos.ConnectorTestStep("เชื่อมต่อแหล่งข้อมูลตัวอย่าง", "SUCCESS",
                    "การเชื่อมต่อจำลองตอบกลับตามปกติ", Math.max(1, elapsedMs(started))));
            received = transactions.simulateForTenant(c.getTenantId(), c.getId(), 3, "MIXED", checkedAt);
            steps.add(new Dtos.ConnectorTestStep("รับข้อมูลธุรกรรม", "SUCCESS",
                    "อ่านข้อมูลตัวอย่างจาก connector ได้ " + received.size() + " รายการ", Math.max(1, elapsedMs(started))));
            steps.add(new Dtos.ConnectorTestStep("ส่งเข้าระบบตรวจจับ", "SUCCESS",
                    "สร้าง event จริงในระบบและรอ Rule Engine ประมวลผล", Math.max(1, elapsedMs(started))));
            resultStatus = "SUCCESS";
            message = "ทดสอบผ่านในโหมดจำลอง — สร้างธุรกรรมและส่งเข้า pipeline ตรวจจับของระบบแล้ว (ไม่ได้เรียกธนาคารภายนอก)";
        } else {
            steps.add(new Dtos.ConnectorTestStep("เชื่อมต่อแหล่งข้อมูลตัวอย่าง", "SKIPPED",
                    "แก้การตั้งค่าหรือเปิดใช้งาน connector ก่อนทดสอบ", 0));
            resultStatus = "FAILED";
            message = "ทดสอบไม่ผ่าน — ตรวจสอบสถานะและปลายทางการเชื่อมต่อ";
        }

        long latencyMs = elapsedMs(started);
        c.setLastTestStatus(resultStatus);
        c.setLastTestMessage(message);
        c.setLastTestAt(checkedAt);
        c.setLastTestLatencyMs((int) Math.min(Integer.MAX_VALUE, latencyMs));
        c.setLastRecordsReceived(received.size());
        repo.save(c);
        audit.log(TenantContext.actorName(), "CONNECTOR_TEST", "connector", String.valueOf(c.getId()),
                java.util.Map.of("name", c.getName(), "status", resultStatus, "recordsReceived", received.size()));
        return new Dtos.ConnectorTestResult(c.getId(), c.getName(), resultStatus, liveCheck ? "LIVE_HTTP" : "DEMO_SIMULATION", checkedAt,
                latencyMs, received.size(), received.size(), message, steps, received);
    }

    private Connector findOwned(Long id) {
        Connector c = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ connector"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(c.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return c;
    }

    @SuppressWarnings("unchecked")
    public Dtos.ConnectorDto toDto(Connector c) {
        Map<String, Object> cfg = c.getConfigJson() == null ? Map.of() :
                JsonUtil.fromJson(c.getConfigJson(), Map.class);
        if (cfg == null) cfg = Map.of();
        return new Dtos.ConnectorDto(c.getId(), c.getName(), c.getType(), c.getStatus(),
                cfg, c.getCreatedAt(), c.getUpdatedAt(), c.getLastTestStatus(), c.getLastTestMessage(),
                c.getLastTestAt(), c.getLastTestLatencyMs(), c.getLastRecordsReceived());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readConfig(Connector c) {
        if (c.getConfigJson() == null || c.getConfigJson().isBlank()) return Map.of();
        Map<String, Object> result = JsonUtil.fromJson(c.getConfigJson(), Map.class);
        return result == null ? Map.of() : result;
    }

    private String firstValue(Map<String, Object> config, String... keys) {
        for (String key : keys) {
            Object value = config.get(key);
            if (value != null && !String.valueOf(value).isBlank()) return String.valueOf(value);
        }
        return "";
    }

    private int checkHttpsEndpoint(String endpoint) throws Exception {
        URI uri = URI.create(endpoint);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("ต้องระบุปลายทาง HTTPS ที่ถูกต้อง โดยไม่มีชื่อผู้ใช้หรือรหัสผ่านใน URL");
        }
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
            throw new IllegalArgumentException("ไม่อนุญาตให้ health check เข้าถึงชื่อเครื่องหรือเครือข่ายภายใน");
        }
        for (InetAddress address : InetAddress.getAllByName(host)) {
            if (isNonPublicAddress(address)) {
                throw new IllegalArgumentException("ปลายทางต้องเป็น IP สาธารณะ; ปฏิเสธ loopback, private, link-local และ reserved address");
            }
        }
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(4))
                .header("User-Agent", "BANKSENTRY-X-Health-Check/1.0")
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private boolean isNonPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return true;
        byte[] bytes = address.getAddress();
        if (address instanceof Inet6Address) {
            int first = bytes[0] & 0xff;
            return (first & 0xfe) == 0xfc; // IPv6 unique-local fc00::/7
        }
        if (address instanceof Inet4Address && bytes.length == 4) {
            int a = bytes[0] & 0xff, b = bytes[1] & 0xff, c = bytes[2] & 0xff;
            return a == 0 || a == 127 || a >= 224 || (a == 100 && b >= 64 && b <= 127)
                    || (a == 192 && b == 0 && c == 0) || (a == 198 && (b == 18 || b == 19));
        }
        return true;
    }

    private String safeError(Exception error) {
        if (error instanceof java.net.http.HttpTimeoutException) return "หมดเวลารอการเชื่อมต่อ (4 วินาที)";
        if (error instanceof IllegalArgumentException) return error.getMessage();
        if (error instanceof java.net.UnknownHostException) return "ไม่พบชื่อโดเมนปลายทาง";
        return error.getMessage() == null ? "เชื่อมต่อปลายทางไม่สำเร็จ" : error.getMessage();
    }

    private long elapsedMs(long startNano) {
        return Math.max(1, (System.nanoTime() - startNano) / 1_000_000L);
    }
}
