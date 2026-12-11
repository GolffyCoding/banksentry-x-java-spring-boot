package com.banksentryx.engine;

import com.banksentryx.config.AppProperties;
import com.banksentryx.domain.SecurityEvent;
import com.banksentryx.dto.Dtos.EventDto;
import com.banksentryx.dto.Dtos.EventIngestRequest;
import com.banksentryx.repository.TenantRepository;
import com.banksentryx.service.SecurityEventService;
import com.banksentryx.util.JsonUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Synthetic event generator — feeds the rule engine with realistic events
 * across domains (banking, payment, AML, blockchain, API, cloud, identity, network).
 * Honours app.event-simulator.enabled.
 */
@Component
public class EventSimulator {

    private static final Logger log = LoggerFactory.getLogger(EventSimulator.class);

    private static final String[] SOURCES = {
            "payment_gateway", "core_banking", "mobile_app", "api_gateway",
            "blockchain_node", "cloud_audit", "iam_service", "network_sensor"
    };

    private static final String[][] SCENARIOS = {
            {"financial.transaction", "transaction"},
            {"payment.qr", "payment"},
            {"payment.card", "payment"},
            {"auth.login", "auth"},
            {"api.request", "api"},
            {"blockchain.transfer", "blockchain"},
            {"cloud.config_change", "cloud"},
            {"network.connection", "network"},
            {"ai.tool_call", "ai"},
            {"aml.transfer", "aml"}
    };

    // IPs / wallets that the seeder registers as malicious in threat intel
    private static final String[] MALICIOUS_IPS = {"203.0.113.66", "198.51.100.23"};
    private static final String[] MALICIOUS_WALLETS = {"0xDEADBEEF1234", "0xBADC0FFEE123"};
    private static final String[] NORMAL_IPS = {"10.0.0.12", "10.0.0.45", "192.168.1.20"};

    private final SecurityEventService events;
    private final TenantRepository tenants;
    private final AppProperties props;
    private final AtomicLong generated = new AtomicLong(0);

    public EventSimulator(SecurityEventService events, TenantRepository tenants, AppProperties props) {
        this.events = events;
        this.tenants = tenants;
        this.props = props;
    }

    @Scheduled(fixedDelayString = "${app.event-simulator.interval-ms:8000}",
               initialDelayString = "3000")
    public void tick() {
        if (!props.getEventSimulator().isEnabled()) return;
        tenants.findAll().forEach(t -> {
            try {
                int burst = 1 + ThreadLocalRandom.current().nextInt(2); // 1-2 events per tick
                for (int i = 0; i < burst; i++) generateFor(t.getId());
            } catch (Exception e) {
                log.warn("Simulator tenant={} error: {}", t.getId(), e.getMessage());
            }
        });
    }

    public EventDto generateFor(Long tenantId) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String[] scenario = SCENARIOS[r.nextInt(SCENARIOS.length)];
        String eventType = scenario[0];
        String source = SOURCES[r.nextInt(SOURCES.length)];

        Map<String, Object> attrs = new HashMap<>();
        attrs.put("channel", pick(r, new String[]{"mobile", "web", "atm", "api", "unknown"}));
        attrs.put("amount", 500 + r.nextInt(250_000));
        attrs.put("currency", "THB");
        attrs.put("transactionStatus", pick(r, new String[]{"completed", "completed", "completed", "failed", "pending"}));
        attrs.put("anomalyScore", r.nextDouble(0, 0.6));

        // Entities
        boolean useMaliciousIp = r.nextInt(100) < 15; // 15% malicious IP
        boolean useMaliciousWallet = eventType.startsWith("blockchain") && r.nextInt(100) < 40;
        String ip = useMaliciousIp ? MALICIOUS_IPS[r.nextInt(MALICIOUS_IPS.length)] : NORMAL_IPS[r.nextInt(NORMAL_IPS.length)];
        String wallet = useMaliciousWallet ? MALICIOUS_WALLETS[r.nextInt(MALICIOUS_WALLETS.length)] : "0x" + Long.toHexString(r.nextLong());

        List<Map<String, Object>> entities = new java.util.ArrayList<>();
        entities.add(Map.of("type", "ip", "reference", ip));
        if (eventType.startsWith("financial") || eventType.startsWith("payment") || eventType.startsWith("aml")) {
            entities.add(Map.of("type", "account", "reference", "acct_" + r.nextInt(1000, 9999)));
            entities.add(Map.of("type", "device", "reference", "dev_" + r.nextInt(1000, 9999)));
        }
        if (eventType.startsWith("blockchain")) {
            entities.add(Map.of("type", "wallet", "reference", wallet));
        }
        if (eventType.startsWith("api")) {
            entities.add(Map.of("type", "apikey", "reference", "key_" + r.nextInt(1000, 9999)));
        }

        EventIngestRequest req = new EventIngestRequest(
                eventType, source, null, Instant.now(),
                entities, attrs, "trace_" + Long.toHexString(r.nextLong()), null);
        // System actor — bypass tenant resolution via the internal ingest method.
        var dto = events.ingestInternal(tenantId, req);
        generated.incrementAndGet();
        return dto;
    }

    public long generatedCount() { return generated.get(); }

    private static String pick(ThreadLocalRandom r, String[] arr) {
        return arr[r.nextInt(arr.length)];
    }
}
