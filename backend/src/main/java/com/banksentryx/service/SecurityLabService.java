package com.banksentryx.service;

import com.banksentryx.domain.SecurityLabRun;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.SecurityLabRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Controlled, synthetic adversary runs stored separately from production security_events. */
@Service
public class SecurityLabService {
    private static final List<Dtos.SecurityLabScenario> SCENARIOS = List.of(
        new Dtos.SecurityLabScenario("CREDENTIAL_STUFFING", "ลองรหัสผ่านซ้ำหลายบัญชี", "บัญชีผู้ใช้", "MITRE T1110", "สูง", "จำลองการเข้าสู่ระบบผิดปกติและการจำกัดอัตราคำขอ"),
        new Dtos.SecurityLabScenario("API_ENUMERATION", "สำรวจ API และสิทธิ์ข้อมูล", "API", "OWASP API1 / API5", "สูง", "จำลองคำขอเข้าถึงข้อมูลข้ามขอบเขตและตรวจการปฏิเสธสิทธิ์"),
        new Dtos.SecurityLabScenario("SQLI_PROBE", "ตรวจจับรูปแบบคำขอผิดปกติ", "เว็บแอป", "OWASP A03", "สูง", "จำลองสัญญาณคำขอที่อาจเป็น injection โดยไม่ส่ง payload ไปยังฐานข้อมูล"),
        new Dtos.SecurityLabScenario("PATH_TRAVERSAL", "สำรวจเส้นทางไฟล์", "เว็บแอป", "OWASP A01", "สูง", "จำลองสัญญาณการขอไฟล์นอกขอบเขต โดยไม่อ่านไฟล์จริง"),
        new Dtos.SecurityLabScenario("SSRF_PROBE", "พยายามเข้าถึงปลายทางภายใน", "เครือข่าย", "OWASP API7", "วิกฤต", "จำลองการตรวจปลายทางภายใน โดยไม่มีการเชื่อมต่อเครือข่ายออก"),
        new Dtos.SecurityLabScenario("PROMPT_INJECTION", "แทรกคำสั่งในข้อมูลวิเคราะห์", "AI", "OWASP LLM01", "สูง", "จำลองคำสั่งแฝงในเนื้อหา โดยไม่เรียกโมเดลภายนอก"),
        new Dtos.SecurityLabScenario("TOOL_ABUSE", "พยายามสั่ง AI ใช้สิทธิ์เกินขอบเขต", "AI", "OWASP LLM06", "วิกฤต", "จำลองคำขอใช้เครื่องมือที่ไม่ได้รับอนุญาตและตรวจ allowlist"),
        new Dtos.SecurityLabScenario("TOKEN_REPLAY", "ใช้ token ซ้ำจาก session อื่น", "ตัวตนและ session", "MITRE T1528", "สูง", "จำลองการใช้ token fingerprint ซ้ำและตรวจการเพิกถอน session"),
        new Dtos.SecurityLabScenario("RATE_ABUSE", "ส่งคำขอ API ถี่ผิดปกติ", "API", "OWASP API4", "สูง", "จำลองคำขอเกินเกณฑ์และประเมินการหน่วงหรือปฏิเสธ"),
        new Dtos.SecurityLabScenario("CLOUD_PRIVILEGE_ESCALATION", "ขอสิทธิ์ Cloud เกินบทบาท", "Cloud", "MITRE T1098", "วิกฤต", "จำลอง principal สิทธิ์อ่านที่ร้องขอสิทธิ์ผู้ดูแลระบบ"),
        new Dtos.SecurityLabScenario("DATA_EXFILTRATION", "ส่งออกข้อมูลเกินขอบเขต", "ข้อมูล/API", "OWASP API3", "สูง", "จำลองปริมาณข้อมูลส่งออกผิดปกติและการระงับงานส่งออก"),
        new Dtos.SecurityLabScenario("BLOCKCHAIN_REORG", "ตรวจพบ Blockchain reorg", "Blockchain", "ความถูกต้องของบัญชี", "สูง", "จำลองบล็อกยืนยันไม่ครบและตั้งรายการเป็น provisional เพื่อตรวจซ้ำ"),
        new Dtos.SecurityLabScenario("HONEYPOT_CREDENTIAL", "ใช้ข้อมูลล่อใน Honeypot", "หลอกล่อและกักกัน", "MITRE T1606", "วิกฤต", "แสดงหน้าตอบกลับสำเร็จจำลองแก่ Red Agent พร้อมกัก session ล่อไว้ในห้องทดลอง")
    );

    private final SecurityLabRepository repository;
    private final SecurityLabDetectionService detection;
    private final AuditLogger audit;

    public SecurityLabService(SecurityLabRepository repository, SecurityLabDetectionService detection, AuditLogger audit) {
        this.repository = repository;
        this.detection = detection;
        this.audit = audit;
    }

    public List<Dtos.SecurityLabScenario> scenarios() { return SCENARIOS; }

    public List<Dtos.SecurityLabRunDto> recent(int limit) {
        Long tenantId = TenantContext.requireTenantId();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return repository.findByTenantIdOrderByRunAtDesc(tenantId, PageRequest.of(0, safeLimit))
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public Dtos.SecurityLabRunDto simulate(Dtos.SecurityLabRunRequest request) {
        if (request == null || request.scenarioCode() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "เลือกสถานการณ์จำลองก่อนเริ่มทดสอบ");
        }
        Dtos.SecurityLabScenario scenario = SCENARIOS.stream()
                .filter(s -> s.code().equals(request.scenarioCode())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "ไม่พบสถานการณ์ใน Security Lab"));

        boolean honeypot = "HONEYPOT_CREDENTIAL".equals(scenario.code());
        SecurityLabDetectionService.Evaluation evaluation = detection.evaluate(scenario.code());
        String attackerView = honeypot
                ? "เห็นหน้าตอบกลับเข้าสู่ระบบสำเร็จ (จำลองใน Honeypot)"
                : "เห็นผลตอบกลับตามสถานการณ์ที่จำลองใน Lab";
        String defenseOutcome = "กฎ Security Lab " + (evaluation.detected() ? "ตรวจพบ" : "ไม่พบ") +
                " และ " + (evaluation.contained() ? "ควบคุมสถานการณ์ได้" : "ไม่เข้าเงื่อนไขควบคุม") +
                " — ใช้สัญญาณสังเคราะห์ ไม่มีผลต่อระบบ Production";
        SecurityLabRun run = repository.save(SecurityLabRun.builder()
                .tenantId(TenantContext.requireTenantId())
                .scenarioCode(scenario.code()).attackFamily(scenario.category()).severity(scenario.severity())
                .attackerView(attackerView).defenseOutcome(defenseOutcome)
                // This deterministic demo does not measure a statistical confidence value.
                .confidence(null).evidenceJson(JsonUtil.toJson(evaluation.evidence())).runAt(Instant.now()).build());
        audit.log(TenantContext.actorName(), "SECURITY_LAB_SIMULATE", "security_lab_run", String.valueOf(run.getId()),
                Map.of("scenario", scenario.code(), "isolated", true));
        return toDto(run);
    }

    public long countSince(Long tenantId, Instant since) {
        return repository.countByTenantIdAndRunAtAfter(tenantId, since);
    }

    @SuppressWarnings("unchecked")
    private Dtos.SecurityLabRunDto toDto(SecurityLabRun run) {
        List<String> evidence = JsonUtil.fromJson(run.getEvidenceJson(), List.class);
        return new Dtos.SecurityLabRunDto(run.getId(), run.getScenarioCode(), run.getAttackFamily(), run.getSeverity(),
                run.getAttackerView(), run.getDefenseOutcome(), run.getConfidence(), evidence == null ? List.of() : evidence,
                run.getRunAt());
    }
}
