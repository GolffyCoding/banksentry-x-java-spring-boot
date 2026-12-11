"use client";

import { useMemo } from "react";
import { Badge, Card, CardHeader, PageHeader } from "@/components/ui";
import { AlertTriangle, CheckCircle2, CircleDashed, ShieldCheck } from "lucide-react";

type State = "present" | "partial" | "missing";
type Control = { name: string; state: State; note: string };
type Group = { title: string; scope: string; controls: Control[] };

const groups: Group[] = [
  { title: "ตัวตนและสิทธิ์", scope: "Zero Trust · Least Privilege", controls: [
    { name: "JWT authentication", state: "present", note: "ตรวจ token ในทุก API ที่ต้องยืนยันตัวตน" },
    { name: "Role-based access (RBAC)", state: "partial", note: "มี role guards บาง endpoint; ยังไม่มี ABAC และ access review" },
    { name: "แยกข้อมูลตาม Tenant", state: "partial", note: "มี tenant scoping ในบริการหลัก แต่ยังต้องทดสอบ BOLA ครบทุก endpoint" },
    { name: "OIDC / OAuth2 และ MFA", state: "missing", note: "ยังไม่มีผู้ให้บริการตัวตนภายนอกหรือ MFA" },
    { name: "อายุ token สั้น / refresh rotation / PAM", state: "missing", note: "ยังไม่มี refresh-token rotation หรือ privileged access management" },
  ]},
  { title: "การปกป้องข้อมูล", scope: "Data classification · Privacy", controls: [
    { name: "รหัสผ่านแบบ BCrypt", state: "present", note: "ใช้ password hashing ไม่เก็บรหัสผ่านแบบอ่านข้อความ" },
    { name: "Audit trail", state: "partial", note: "บันทึก privileged actions และมี hash chain; ยังไม่ส่งออก SIEM" },
    { name: "TLS สำหรับการเชื่อมต่อ", state: "partial", note: "บังคับ HTTPS เฉพาะการตรวจ connector; TLS ภายนอกขึ้นกับ reverse proxy" },
    { name: "Encryption at rest / KMS / field encryption", state: "missing", note: "ยังไม่มีการตั้งค่า key management และ field-level encryption" },
    { name: "ปกปิด PII / retention / secure deletion", state: "missing", note: "ยังไม่มีวงจรจัดชั้น เก็บรักษา และลบข้อมูลครบชุด" },
  ]},
  { title: "ความปลอดภัยแอปและ API", scope: "OWASP API Security Top 10", controls: [
    { name: "คำสั่งฐานข้อมูลแบบ parameterized", state: "present", note: "ใช้ Spring Data JPA / repository queries" },
    { name: "Rate limiting", state: "partial", note: "มี limiter ในหน่วยความจำของโปรเซสเดียว; ยังไม่เหมาะกับหลาย instance" },
    { name: "SSRF protection สำหรับ connector", state: "partial", note: "จำกัด HTTPS และปลายทางภายในบางประเภท; ยังไม่มี egress proxy หรือป้องกัน DNS rebinding ครบ" },
    { name: "CSP และ security headers", state: "partial", note: "มี CSP และปิด frame embedding ที่ API; นโยบายเว็บต้องตรวจที่ edge เพิ่ม" },
    { name: "BOLA, CSRF, injection, SAST / DAST", state: "missing", note: "ยังไม่มีผล security test matrix ในรุ่นนี้" },
  ]},
  { title: "ความปลอดภัย AI", scope: "OWASP LLM Security · NIST AI RMF", controls: [
    { name: "จำกัดเครื่องมือด้วย allowlist", state: "partial", note: "กำหนด allowlist ต่อ agent; AI investigation ปัจจุบันเป็นการจำลอง" },
    { name: "Prompt injection / RAG leakage tests", state: "missing", note: "มี scenario สังเคราะห์ใน Lab แต่ยังไม่ใช่ผลทดสอบโมเดลจริง" },
    { name: "ตรวจ schema output / model supply chain", state: "missing", note: "ยังไม่มี provider/model verification และ output validation pipeline" },
    { name: "จำกัด loop, token และค่าใช้จ่าย", state: "partial", note: "มี max steps, timeout และ token budget ใน config; ยังไม่มี quota enforcement จาก provider" },
  ]},
  { title: "โครงสร้างพื้นฐาน", scope: "Secure by Design · Supply Chain", controls: [
    { name: "Backend container ทำงานแบบ non-root", state: "present", note: "กำหนด UID 10001 ใน Dockerfile" },
    { name: "Secrets management", state: "missing", note: "ตัวอย่าง deployment ยังส่ง secrets ผ่าน environment variables" },
    { name: "Network policy / private segmentation / egress control", state: "missing", note: "ต้องกำหนดในสภาพแวดล้อมติดตั้งจริง" },
    { name: "Read-only filesystem / signed image / SBOM", state: "missing", note: "ยังไม่มีการตั้งค่าและหลักฐาน supply-chain ในโครงการ" },
    { name: "สำรองและทดสอบ restore", state: "missing", note: "ยังไม่มีรายงาน backup restore หรือ failover test" },
  ]},
  { title: "ความทนทานและเกณฑ์ทดสอบ", scope: "NFR targets · Definition of Done", controls: [
    { name: "API latency p50 / p95 และ 5xx", state: "present", note: "วัดในโปรเซสปัจจุบัน; p95 ใช้คำขอล่าสุดไม่เกิน 1,000 รายการ" },
    { name: "Detection latency p95", state: "present", note: "คำนวณจากเวลา ingest ถึงประมวลผลของเหตุการณ์ที่บันทึกในฐานข้อมูล" },
    { name: "API p95 ≤ 300 ms / detection p95 ≤ 5 s", state: "partial", note: "เป็นเป้าหมายออกแบบ ต้อง benchmark ก่อนยืนยันว่าผ่าน" },
    { name: "Kafka / Redis / Neo4j, DLQ, retries, circuit breaker", state: "missing", note: "ยังไม่มีองค์ประกอบและผล integration/resilience test เหล่านี้" },
    { name: "Precision / recall / F1 และ DR benchmark", state: "partial", note: "คำนวณ precision จากเคสที่มนุษย์ทบทวนได้; recall และ F1 ยังไม่มี false-negative labels" },
  ]},
];

const stateText: Record<State, string> = { present: "มีในโค้ด", partial: "มีบางส่วน", missing: "ยังไม่มี" };
const stateClass: Record<State, string> = {
  present: "border-ok/25 bg-ok/10 text-ok",
  partial: "border-warn/25 bg-warn/10 text-warn",
  missing: "border-danger/25 bg-danger/10 text-danger",
};

export default function SecurityPosturePage() {
  const counts = useMemo(() => groups.flatMap((group) => group.controls).reduce((acc, control) => {
    acc[control.state] += 1;
    return acc;
  }, { present: 0, partial: 0, missing: 0 } as Record<State, number>), []);

  return <div className="space-y-6">
    <PageHeader title="มาตรฐานและสถานะความปลอดภัย" subtitle="เช็กลิสต์จากการตรวจโค้ดรุ่นนี้ · สถานะนี้ไม่ใช่ใบรับรองหรือผล penetration test" />
    <Card className="border-warn/30 bg-warn/5">
      <div className="flex items-start gap-3"><AlertTriangle className="mt-0.5 shrink-0 text-warn" size={20} /><div><h2 className="font-semibold text-slate-100">เป้าหมายที่ต้องวัดก่อนยืนยัน</h2><p className="mt-1 text-sm leading-6 text-slate-500">SLA 99.9%, latency, RPO/RTO และความแม่นยำเป็นเป้าหมายการออกแบบ ผลที่แดชบอร์ดแสดงเป็นการวัดจากโปรเซสและข้อมูลที่มีอยู่เท่านั้น ต้องทดสอบโหลด ความทนทาน และกู้คืนระบบก่อนประกาศว่าผ่านเกณฑ์</p></div></div>
    </Card>
    <div className="grid gap-3 sm:grid-cols-3">
      <SummaryCard title="มีในโค้ด" value={counts.present} state="present" />
      <SummaryCard title="มีบางส่วน" value={counts.partial} state="partial" />
      <SummaryCard title="ยังไม่มี" value={counts.missing} state="missing" />
    </div>
    <div className="grid gap-4 xl:grid-cols-2">{groups.map((group) => <Card key={group.title} className="p-0">
      <CardHeader title={group.title} subtitle={group.scope} />
      <div className="divide-y divide-bg-border">{group.controls.map((control) => <div key={control.name} className="flex items-start justify-between gap-3 px-4 py-3">
        <div className="min-w-0"><p className="text-sm font-medium text-slate-200">{control.name}</p><p className="mt-1 text-xs leading-5 text-slate-500">{control.note}</p></div>
        <Badge className={`shrink-0 ${stateClass[control.state]}`}>{stateText[control.state]}</Badge>
      </div>)}</div>
    </Card>)}</div>
    <Card>
      <CardHeader title="กรอบอ้างอิง" subtitle="เอกสารต้นทางสำหรับการตรวจสอบและพัฒนา controls" />
      <div className="flex flex-wrap gap-2">
        <a className="btn-secondary" href="https://api-security.owasp.org/editions/2023/en/0x00-header/" target="_blank" rel="noreferrer">OWASP API Security Top 10 ↗</a>
        <a className="btn-secondary" href="https://genai.owasp.org/resource/owasp-genai-llm-top-10-2026/" target="_blank" rel="noreferrer">OWASP LLM Top 10 ↗</a>
        <a className="btn-secondary" href="https://www.nist.gov/itl/ai-risk-management-framework" target="_blank" rel="noreferrer">NIST AI RMF ↗</a>
      </div>
      <div className="mt-4 flex items-start gap-2 text-xs leading-5 text-slate-500"><ShieldCheck className="mt-0.5 shrink-0 text-brand" size={15} />การประเมินสถานะเป็นรายการตรวจระดับโค้ด ไม่มีการยืนยันความสอดคล้องกับมาตรฐาน จนกว่าจะมีหลักฐานการตั้งค่า การทดสอบ และการปฏิบัติงานจริง</div>
    </Card>
  </div>;
}

function SummaryCard({ title, value, state }: { title: string; value: number; state: State }) {
  const Icon = state === "present" ? CheckCircle2 : state === "partial" ? CircleDashed : AlertTriangle;
  return <Card className="p-4"><div className="flex items-center justify-between"><p className="text-sm text-slate-500">{title}</p><Icon className={state === "present" ? "text-ok" : state === "partial" ? "text-warn" : "text-danger"} size={18} /></div><p className="mt-2 text-3xl font-semibold text-slate-100">{value}</p></Card>;
}
