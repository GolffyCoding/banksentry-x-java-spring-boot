package com.banksentryx.config;

import com.banksentryx.domain.*;
import com.banksentryx.repository.*;
import com.banksentryx.util.JsonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Seeds a default tenant, demo users, connectors, rules, policies, AI agents and threat intel.
 * Idempotent — runs only when tables are empty.
 */
@Slf4j
@Component
@Order(1)
public class DataSeeder implements CommandLineRunner {

    private final TenantRepository tenants;
    private final UserRepository users;
    private final ConnectorRepository connectors;
    private final DetectionRuleRepository rules;
    private final ResponsePolicyRepository policies;
    private final AIAgentRepository agents;
    private final ThreatIntelRepository threatIntel;
    private final SystemSettingRepository settings;
    private final PasswordEncoder encoder;

    public DataSeeder(TenantRepository tenants, UserRepository users, ConnectorRepository connectors,
                      DetectionRuleRepository rules, ResponsePolicyRepository policies,
                      AIAgentRepository agents, ThreatIntelRepository threatIntel,
                      SystemSettingRepository settings, PasswordEncoder encoder) {
        this.tenants = tenants;
        this.users = users;
        this.connectors = connectors;
        this.rules = rules;
        this.policies = policies;
        this.agents = agents;
        this.threatIntel = threatIntel;
        this.settings = settings;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (tenants.count() > 0) {
            log.info("DataSeeder: tenant มีอยู่แล้ว ข้าม seeding");
            return;
        }
        log.info("DataSeeder: เริ่ม seeding ข้อมูลตัวอย่าง...");

        Tenant t = tenants.save(Tenant.builder()
                .code("tenant_demo")
                .name("ธนาคารตัวอย่าง (Demo Bank)")
                .description("Tenant สาธิตของ BANKSENTRY X")
                .active(true)
                .build());

        String hash = encoder.encode("password123");
        users.save(User.builder().tenantId(t.getId()).username("admin").passwordHash(hash)
                .email("admin@demo.bank").displayName("ผู้ดูแลระบบ").role("TENANT_ADMIN").active(true).build());
        users.save(User.builder().tenantId(t.getId()).username("soc").passwordHash(hash)
                .email("soc@demo.bank").displayName("นักวิเคราะห์ SOC").role("SOC_ANALYST").active(true).build());
        users.save(User.builder().tenantId(t.getId()).username("fraud").passwordHash(hash)
                .email("fraud@demo.bank").displayName("นักวิเคราะห์ Fraud").role("FRAUD_ANALYST").active(true).build());
        users.save(User.builder().tenantId(t.getId()).username("aml").passwordHash(hash)
                .email("aml@demo.bank").displayName("นักสอบสวน AML").role("AML_INVESTIGATOR").active(true).build());
        users.save(User.builder().tenantId(t.getId()).username("auditor").passwordHash(hash)
                .email("audit@demo.bank").displayName("ผู้ตรวจสอบ Compliance").role("COMPLIANCE_AUDITOR").active(true).build());

        // Platform-level SUPER_ADMIN (tenantId=null) for tenant CRUD and global operations.
        // In production this account should be created out-of-band with a strong random password.
        users.save(User.builder().tenantId(null).username("superadmin").passwordHash(hash)
                .email("ops@banksentryx.io").displayName("Platform Super Admin").role("SUPER_ADMIN").active(true).build());

        // Connectors
        connectors.save(Connector.builder().tenantId(t.getId()).name("Payment Gateway").type("PAYMENT")
                .status("ACTIVE").configJson(JsonUtil.toJson(Map.of("endpoint", "https://pay.demo.bank", "apiKey", "sk_demo"))).build());
        connectors.save(Connector.builder().tenantId(t.getId()).name("Core Banking").type("BANKING")
                .status("ACTIVE").configJson(JsonUtil.toJson(Map.of("endpoint", "https://core.demo.bank"))).build());
        connectors.save(Connector.builder().tenantId(t.getId()).name("EVM Node (Sepolia)").type("BLOCKCHAIN")
                .status("ACTIVE").configJson(JsonUtil.toJson(Map.of("chain", "sepolia", "rpc", "https://rpc.demo.bank"))).build());
        connectors.save(Connector.builder().tenantId(t.getId()).name("API Gateway").type("API")
                .status("ACTIVE").configJson(JsonUtil.toJson(Map.of("endpoint", "https://api.demo.bank"))).build());
        connectors.save(Connector.builder().tenantId(t.getId()).name("Cloud Audit Log").type("CLOUD")
                .status("INACTIVE").configJson(JsonUtil.toJson(Map.of("provider", "aws"))).build());
        connectors.save(Connector.builder().tenantId(t.getId()).name("IAM Service").type("IAM")
                .status("ACTIVE").configJson(JsonUtil.toJson(Map.of("endpoint", "https://iam.demo.bank"))).build());

        // Detection rules
        rules.save(DetectionRule.builder().tenantId(t.getId())
                .name("High-value transaction").description("ธุรกรรมมูลค่าสูงเกิน 200,000 บาท")
                .eventType("financial.transaction").severity("HIGH").enabled(true).priority(50)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "amount", "operator", "gte", "value", "200000"))))
                .version(1).build());
        rules.save(DetectionRule.builder().tenantId(t.getId())
                .name("Login failure spike").description("สถานะธุรกรรมล้มเหลว")
                .eventType("auth.login").severity("MEDIUM").enabled(true).priority(70)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "transactionStatus", "operator", "eq", "value", "failed"))))
                .version(1).build());
        rules.save(DetectionRule.builder().tenantId(t.getId())
                .name("Suspicious wallet interaction").description("กระเป๋า wallet ในรายการ Threat Intelligence")
                .eventType("blockchain.transfer").severity("HIGH").enabled(true).priority(40)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "threatMatched", "operator", "eq", "value", "true"))))
                .version(1).build());
        rules.save(DetectionRule.builder().tenantId(t.getId())
                .name("Unknown channel high amount").description("ช่องทางไม่รู้จัก + มูลค่าสูง")
                .eventType("*").severity("MEDIUM").enabled(true).priority(90)
                .conditionsJson(JsonUtil.toJson(List.of(
                        Map.of("field", "channel", "operator", "eq", "value", "unknown"),
                        Map.of("field", "amount", "operator", "gte", "value", "100000")
                )))
                .version(1).build());

        // Response policies (L0-L4)
        policies.save(ResponsePolicy.builder().tenantId(t.getId())
                .name("Observe & log").description("บันทึกและสังเกตเหตุการณ์ (L0)")
                .level("L0").actionType("LOG_OBSERVATION").autoExecute(true).requiresApproval(false).enabled(true)
                .conditionsJson("[]").build());
        policies.save(ResponsePolicy.builder().tenantId(t.getId())
                .name("Alert & create incident").description("แจ้งเตือนและสร้าง incident (L1)")
                .level("L1").actionType("ALERT_INCIDENT").autoExecute(true).requiresApproval(false).enabled(true)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "riskLevel", "operator", "gte", "value", "MEDIUM")))).build());
        policies.save(ResponsePolicy.builder().tenantId(t.getId())
                .name("Revoke session").description("เพิกถอน session ที่น่าสงสัย (L2)")
                .level("L2").actionType("REVOKE_SESSION").autoExecute(true).requiresApproval(false).enabled(true)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "riskLevel", "operator", "gte", "value", "HIGH")))).build());
        policies.save(ResponsePolicy.builder().tenantId(t.getId())
                .name("Disable API key").description("ระงับ API key ที่ถูกบุกรุก (L3)")
                .level("L3").actionType("DISABLE_API_KEY").autoExecute(true).requiresApproval(false).enabled(true)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "riskLevel", "operator", "gte", "value", "CRITICAL")))).build());
        policies.save(ResponsePolicy.builder().tenantId(t.getId())
                .name("Freeze financial account").description("ระงับบัญชีการเงิน (L4) — ต้องมีการอนุมัติเสมอ")
                .level("L4").actionType("FREEZE_ACCOUNT").autoExecute(false).requiresApproval(true).enabled(true)
                .conditionsJson(JsonUtil.toJson(List.of(Map.of("field", "riskLevel", "operator", "eq", "value", "CRITICAL")))).build());

        // AI agents (8 per spec)
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Security Analyst").role("SECURITY_ANALYST")
                .purpose("วิเคราะห์ security events และ attack chain")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read", "threatintel.lookup")))
                .tokenBudget(4096).timeoutSec(30).maxSteps(6).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Fraud Analyst").role("FRAUD_ANALYST")
                .purpose("วิเคราะห์ transaction patterns ที่ผิดปกติ")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read", "threatintel.lookup")))
                .tokenBudget(4096).timeoutSec(30).maxSteps(6).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("AML Analyst").role("AML_ANALYST")
                .purpose("สรุปกิจกรรมทางการเงินที่น่าสงสัย")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read")))
                .tokenBudget(4096).timeoutSec(30).maxSteps(6).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Blockchain Analyst").role("BLOCKCHAIN_ANALYST")
                .purpose("วิเคราะห์ wallet และ contract events")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read", "threatintel.lookup")))
                .tokenBudget(4096).timeoutSec(30).maxSteps(6).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Incident Investigator").role("INCIDENT_INVESTIGATOR")
                .purpose("เชื่อมโยง evidence และ timeline")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read")))
                .tokenBudget(6144).timeoutSec(45).maxSteps(8).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Vulnerability Analyst").role("VULN_ANALYST")
                .purpose("วิเคราะห์ source code และ scan results")
                .toolAllowlistJson(JsonUtil.toJson(List.of("incident.read")))
                .tokenBudget(4096).timeoutSec(30).maxSteps(6).modelVersion("mock-v1").promptVersion("v1").enabled(false).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Response Planner").role("RESPONSE_PLANNER")
                .purpose("เสนอ action ตาม policy (ไม่มีสิทธิ์ execute โดยตรง)")
                .toolAllowlistJson(JsonUtil.toJson(List.of("incident.read", "policy.read")))
                .tokenBudget(2048).timeoutSec(20).maxSteps(4).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());
        agents.save(AIAgent.builder().tenantId(t.getId()).name("Compliance Assistant").role("COMPLIANCE_ASSISTANT")
                .purpose("ค้นข้อมูลจาก policy และ evidence สำหรับ audit")
                .toolAllowlistJson(JsonUtil.toJson(List.of("evidence.read", "incident.read")))
                .tokenBudget(2048).timeoutSec(20).maxSteps(4).modelVersion("mock-v1").promptVersion("v1").enabled(true).build());

        // Threat intel — must match the malicious IPs/wallets in EventSimulator
        threatIntel.save(ThreatIntel.builder().tenantId(t.getId())
                .indicatorType("IP").indicatorValue("203.0.113.66").reputation("MALICIOUS")
                .source("demo-feed").confidence(new BigDecimal("0.92")).license("demo").build());
        threatIntel.save(ThreatIntel.builder().tenantId(t.getId())
                .indicatorType("IP").indicatorValue("198.51.100.23").reputation("MALICIOUS")
                .source("demo-feed").confidence(new BigDecimal("0.88")).license("demo").build());
        threatIntel.save(ThreatIntel.builder().tenantId(t.getId())
                .indicatorType("WALLET").indicatorValue("0xDEADBEEF1234").reputation("MALICIOUS")
                .source("chainalysis-demo").confidence(new BigDecimal("0.95")).license("demo").build());
        threatIntel.save(ThreatIntel.builder().tenantId(t.getId())
                .indicatorType("WALLET").indicatorValue("0xBADC0FFEE123").reputation("SUSPICIOUS")
                .source("chainalysis-demo").confidence(new BigDecimal("0.71")).license("demo").build());

        // System settings
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("detection").key("highRiskThreshold").value("70").build());
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("detection").key("criticalRiskThreshold").value("85").build());
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("detection").key("autoCreateIncidentThreshold").value("60").build());
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("response").key("autoExecuteL2").value("true").build());
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("response").key("autoExecuteL3").value("true").build());
        settings.save(SystemSetting.builder().tenantId(t.getId()).category("response").key("l4RequiresApproval").value("true").build());

        log.info("DataSeeder: สร้าง tenant={}, users=6 (incl. superadmin), connectors=6, rules=4, policies=5, agents=8, threatIntel=4, settings=6",
                t.getCode());
        log.info("=== ข้อมูลเข้าระบบ (Demo) === username=admin / soc / fraud / aml / auditor — password=password123");
        log.info("=== Platform === username=superadmin — password=password123 (tenant CRUD only)");
    }
}
