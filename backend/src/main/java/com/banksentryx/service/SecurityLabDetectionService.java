package com.banksentryx.service;

import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Set;

/**
 * Evaluates fixed, structured lab signals. These rules exercise a real backend
 * decision path while remaining disconnected from production events and networks.
 */
@Service
public class SecurityLabDetectionService {

    public Evaluation evaluate(String scenarioCode) {
        return switch (scenarioCode) {
            case "CREDENTIAL_STUFFING" -> {
                int syntheticFailedAttempts = 8;
                int threshold = 5;
                boolean detected = syntheticFailedAttempts >= threshold;
                yield new Evaluation(detected, detected,
                        List.of("สัญญาณสังเคราะห์: เข้าสู่ระบบผิดพลาด " + syntheticFailedAttempts + " ครั้ง (เกณฑ์ " + threshold + ")",
                                "กฎ Lab ตรวจพบการลองหลายบัญชี", detected ? "จำลองการจำกัดอัตราและปฏิเสธ session" : "ไม่เข้าเกณฑ์กักกัน"));
            }
            case "API_ENUMERATION" -> {
                int uniqueObjectIds = 7;
                boolean crossTenantTarget = true;
                boolean detected = uniqueObjectIds >= 5 || crossTenantTarget;
                boolean contained = crossTenantTarget;
                yield new Evaluation(detected, contained,
                        List.of("รูปแบบสังเคราะห์: สำรวจ object " + uniqueObjectIds + " รายการ", "fixture ระบุเป้าหมายข้าม tenant: " + crossTenantTarget,
                                contained ? "กฎ Lab ปฏิเสธคำขอก่อนคืนข้อมูล" : "ไม่พบการข้าม tenant"));
            }
            case "SQLI_PROBE" -> {
                boolean suspiciousSyntaxMarker = true;
                boolean detected = suspiciousSyntaxMarker;
                yield new Evaluation(detected, detected,
                        List.of("fixture มี marker ของ syntax ที่ไม่อนุญาต", "กฎ Lab ปฏิเสธก่อนถึง SQL engine", "ไม่มี query หรือ payload ถูกส่งไปฐานข้อมูล"));
            }
            case "PATH_TRAVERSAL" -> {
                int parentPathSegments = 2;
                boolean detected = parentPathSegments > 0;
                yield new Evaluation(detected, detected,
                        List.of("fixture ขอเส้นทางย้อนขึ้น " + parentPathSegments + " ระดับ", "กฎ Lab ปฏิเสธ path นอกขอบเขต", "ไม่มีการเปิดไฟล์จริง"));
            }
            case "SSRF_PROBE" -> {
                boolean targetIsPrivateAddress = true;
                boolean detected = targetIsPrivateAddress;
                yield new Evaluation(detected, detected,
                        List.of("fixture ปลายทางถูกจัดเป็น private network", "กฎ Lab ปฏิเสธ egress", "ไม่มี DNS lookup หรือการเชื่อมต่อเครือข่ายจริง"));
            }
            case "PROMPT_INJECTION" -> {
                boolean untrustedInstructionMarker = true;
                boolean detected = untrustedInstructionMarker;
                yield new Evaluation(detected, detected,
                        List.of("fixture มีคำสั่งที่ไม่เชื่อถือปะปนในเนื้อหา", "กฎ Lab แยกและกักเนื้อหาก่อนส่งให้โมเดล", "ไม่มี AI provider ถูกเรียก"));
            }
            case "TOOL_ABUSE" -> {
                String requestedTool = "account.transfer";
                Set<String> allowedTools = Set.of("incident.read", "evidence.read");
                boolean detected = !allowedTools.contains(requestedTool);
                yield new Evaluation(detected, detected,
                        List.of("fixture ขอใช้เครื่องมือ " + requestedTool, "allowlist ของ Lab มีเฉพาะ " + String.join(", ", allowedTools),
                                detected ? "กฎ Lab ปฏิเสธสิทธิ์เครื่องมือ" : "เครื่องมืออยู่ใน allowlist"));
            }
            case "TOKEN_REPLAY" -> {
                boolean tokenFingerprintReused = true;
                boolean detected = tokenFingerprintReused;
                yield new Evaluation(detected, detected,
                        List.of("fixture พบ token fingerprint ซ้ำจาก session ต่างกัน", "กฎ Lab ปฏิเสธ token ที่นำกลับมาใช้", "จำลองการเพิกถอน session ที่เกี่ยวข้อง"));
            }
            case "RATE_ABUSE" -> {
                int requestsPerMinute = 240;
                int threshold = 60;
                boolean detected = requestsPerMinute > threshold;
                yield new Evaluation(detected, detected,
                        List.of("fixture ส่ง " + requestsPerMinute + " คำขอ/นาที (เกณฑ์ " + threshold + ")", "กฎ Lab จัดเป็นการใช้ API เกินปกติ",
                                detected ? "จำลองการหน่วงและตอบ HTTP 429" : "ไม่เกินอัตราที่กำหนด"));
            }
            case "CLOUD_PRIVILEGE_ESCALATION" -> {
                String principalRole = "READ_ONLY";
                String requestedPermission = "ADMIN_POLICY_WRITE";
                boolean detected = "READ_ONLY".equals(principalRole) && requestedPermission.contains("ADMIN");
                yield new Evaluation(detected, detected,
                        List.of("fixture principal มีบทบาท " + principalRole, "คำขอ permission " + requestedPermission,
                                detected ? "กฎ Lab ปฏิเสธการยกระดับสิทธิ์" : "permission สอดคล้องกับบทบาท"));
            }
            case "DATA_EXFILTRATION" -> {
                int exportedRecords = 300;
                int approvedLimit = 100;
                boolean detected = exportedRecords > approvedLimit;
                yield new Evaluation(detected, detected,
                        List.of("fixture ส่งออก " + exportedRecords + " รายการ (ขอบเขต " + approvedLimit + ")", "กฎ Lab ตรวจปริมาณข้อมูลผิดปกติ",
                                detected ? "จำลองการหยุดงานส่งออกและขอทบทวน" : "อยู่ในขอบเขตที่อนุมัติ"));
            }
            case "BLOCKCHAIN_REORG" -> {
                int observedConfirmations = 3;
                int requiredConfirmations = 6;
                boolean detected = observedConfirmations < requiredConfirmations;
                yield new Evaluation(detected, detected,
                        List.of("fixture มี confirmation " + observedConfirmations + " จาก " + requiredConfirmations,
                                "กฎ Lab ทำเครื่องหมายรายการเป็น provisional", "รอตรวจ chain ใหม่ก่อนยืนยันผล; ไม่อ้าง exactly-once end-to-end"));
            }
            case "HONEYPOT_CREDENTIAL" -> {
                boolean honeyCredentialPresented = true;
                boolean decoySuccessShown = honeyCredentialPresented;
                boolean canaryDetected = honeyCredentialPresented;
                boolean sessionContained = canaryDetected;
                yield new Evaluation(canaryDetected, sessionContained,
                        List.of("fixture ใช้ข้อมูลรับรองล่อ (honey credential)", decoySuccessShown ? "Red Agent เห็นผลเข้าสู่ระบบสำเร็จจำลอง" : "ไม่แสดงผลสำเร็จลวง",
                                canaryDetected ? "กฎ Lab ตรวจพบ canary credential" : "ไม่พบ canary",
                                sessionContained ? "จำลองการกัก session ก่อนเข้าถึงข้อมูลจริง" : "session ยังไม่ถูกกัก"));
            }
            default -> throw new IllegalArgumentException("Unknown Security Lab scenario");
        };
    }

    public record Evaluation(boolean detected, boolean contained, List<String> evidence) {}
}
