import { clsx, type ClassValue } from "clsx";
import { twMerge } from "tailwind-merge";

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs));
}

export function formatNumber(n: number | null | undefined): string {
  if (n == null) return "—";
  return new Intl.NumberFormat("th-TH").format(n);
}

export function formatBaht(n: number | null | undefined): string {
  if (n == null) return "—";
  return new Intl.NumberFormat("th-TH", { style: "currency", currency: "THB", maximumFractionDigits: 2 }).format(n);
}

const ROLE_LABELS: Record<string, string> = {
  TENANT_ADMIN: "ผู้ดูแลระบบธนาคาร",
  SUPER_ADMIN: "ผู้ดูแลแพลตฟอร์ม",
  SOC_ANALYST: "เจ้าหน้าที่ศูนย์เฝ้าระวัง",
  FRAUD_ANALYST: "เจ้าหน้าที่ป้องกันทุจริต",
  AML_INVESTIGATOR: "เจ้าหน้าที่ตรวจสอบ AML",
  COMPLIANCE_AUDITOR: "เจ้าหน้าที่กำกับดูแล",
};

export function roleLabel(role: string | null | undefined): string {
  return role ? ROLE_LABELS[role] || role.replaceAll("_", " ") : "ไม่ระบุบทบาท";
}

const STATUS_LABELS: Record<string, string> = {
  ACTIVE: "เปิดใช้งาน", INACTIVE: "ปิดใช้งาน", ERROR: "ขัดข้อง",
  OPEN: "เปิดใหม่", INVESTIGATING: "กำลังตรวจสอบ", CONTAINED: "ควบคุมแล้ว",
  RESOLVED: "แก้ไขแล้ว", CLOSED: "ปิดแล้ว", REQUESTED: "รอดำเนินการ",
  PENDING: "รอดำเนินการ", APPROVED: "อนุมัติแล้ว", EXECUTED: "ดำเนินการแล้ว",
  FAILED: "ไม่สำเร็จ", REJECTED: "ปฏิเสธ", COMPLETED: "สำเร็จ",
  ROLLED_BACK: "ย้อนกลับแล้ว", SKIPPED: "ข้ามการทำงาน", AUTO: "อัตโนมัติ",
  SUCCESS: "สำเร็จ", SIMULATED: "จำลอง", REVIEW: "รอตรวจสอบ",
  COMPLETED_TRANSACTION: "สำเร็จ", BLOCKED: "ระงับไว้", FAILED_TRANSACTION: "ไม่สำเร็จ",
};

export function statusLabel(status: string | null | undefined): string {
  if (!status) return "ไม่ระบุสถานะ";
  return STATUS_LABELS[status.toUpperCase()] || status;
}

const SEVERITY_LABELS: Record<string, string> = {
  CRITICAL: "วิกฤต", HIGH: "สูง", MEDIUM: "ปานกลาง", LOW: "ต่ำ", INFO: "ข้อมูล",
};

export function severityLabel(severity: string | null | undefined): string {
  if (!severity) return "ไม่ระบุ";
  return SEVERITY_LABELS[severity.toUpperCase()] || severity;
}

export function transactionStatusLabel(status: string | null | undefined): string {
  if (!status) return "ไม่ระบุ";
  const normalized = status.toLowerCase();
  const labels: Record<string, string> = {
    completed: "สำเร็จ", approved: "อนุมัติ", pending: "รอตรวจสอบ",
    review: "เข้าคิวตรวจสอบ", failed: "ไม่สำเร็จ", rejected: "ปฏิเสธ", blocked: "ระงับไว้",
  };
  return labels[normalized] || statusLabel(status);
}

export function eventTypeLabel(eventType: string | null | undefined): string {
  const labels: Record<string, string> = {
    "financial.transaction": "ธุรกรรมทางการเงิน",
    "payment.qr": "ชำระเงินด้วย QR",
    "payment.card": "ชำระเงินด้วยบัตร",
    "aml.transfer": "โอนเงินที่ต้องตรวจสอบ AML",
    "auth.login": "เข้าสู่ระบบ",
    "api.request": "เรียกใช้ API",
    "blockchain.transfer": "โอนสินทรัพย์ดิจิทัล",
    "cloud.config_change": "เปลี่ยนการตั้งค่าระบบคลาวด์",
    "network.connection": "เชื่อมต่อเครือข่าย",
    "ai.tool_call": "เรียกใช้เครื่องมือ AI",
  };
  if (!eventType) return "ไม่ระบุเหตุการณ์";
  return labels[eventType] || eventType.replaceAll(".", " · ");
}

export function connectorTypeLabel(type: string | null | undefined): string {
  const labels: Record<string, string> = {
    BANKING: "ระบบธนาคารหลัก", PAYMENT: "ระบบชำระเงิน", BLOCKCHAIN: "เครือข่ายสินทรัพย์ดิจิทัล",
    API: "บริการ API", CLOUD: "ระบบคลาวด์", NETWORK: "เครือข่าย", IAM: "จัดการตัวตนผู้ใช้", AI: "บริการ AI",
  };
  return type ? labels[type.toUpperCase()] || type : "ไม่ระบุประเภท";
}

export function responseActionLabel(action: string | null | undefined): string {
  const labels: Record<string, string> = {
    LOG_OBSERVATION: "บันทึกเพื่อติดตาม", ALERT_INCIDENT: "แจ้งเตือนและเปิดเหตุการณ์",
    REVOKE_SESSION: "ยกเลิกเซสชัน", RATE_LIMIT: "จำกัดคำขอชั่วคราว", DISABLE_API_KEY: "ปิดกุญแจ API",
    DISABLE_INTEGRATION: "ปิดตัวเชื่อมต่อ", QUARANTINE_ENDPOINT: "กักกันปลายทาง",
    ISOLATE_WORKLOAD: "แยกระบบที่ได้รับผลกระทบ", FREEZE_ACCOUNT: "ระงับบัญชี", TRANSFER_FUNDS: "ย้ายเงิน",
    DELETE_DATA: "ลบข้อมูล", NOTIFY_WEBHOOK: "แจ้งระบบที่เชื่อมต่อ", APPROVE: "อนุมัติ", REJECT: "ปฏิเสธ",
  };
  return action ? labels[action] || action.replaceAll("_", " ") : "ไม่ระบุ";
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  try {
    return new Date(iso).toLocaleString("th-TH", {
      year: "numeric", month: "2-digit", day: "2-digit",
      hour: "2-digit", minute: "2-digit", second: "2-digit",
    });
  } catch {
    return String(iso);
  }
}

export function formatRelative(iso: string | null | undefined): string {
  if (!iso) return "—";
  try {
    const diff = Date.now() - new Date(iso).getTime();
    const s = Math.floor(diff / 1000);
    if (s < 60) return `${s} วินาทีที่แล้ว`;
    if (s < 3600) return `${Math.floor(s / 60)} นาทีที่แล้ว`;
    if (s < 86400) return `${Math.floor(s / 3600)} ชั่วโมงที่แล้ว`;
    return `${Math.floor(s / 86400)} วันที่แล้ว`;
  } catch {
    return String(iso);
  }
}

export function severityColor(s: string | undefined): string {
  switch ((s || "").toUpperCase()) {
    case "CRITICAL": return "tone-critical";
    case "HIGH": return "tone-high";
    case "MEDIUM": return "tone-medium";
    case "LOW": return "tone-low";
    default: return "tone-neutral";
  }
}

export function levelColor(l: string | undefined): string {
  switch ((l || "").toUpperCase()) {
    case "L4": return "tone-critical";
    case "L3": return "tone-high";
    case "L2": return "tone-medium";
    case "L1": return "tone-low";
    case "L0": return "tone-neutral";
    default: return "tone-neutral";
  }
}

export function statusColor(s: string | undefined): string {
  switch ((s || "").toUpperCase()) {
    case "OPEN": case "REQUESTED": case "PENDING":
      return "tone-low";
    case "INVESTIGATING": case "ACTIVE":
      return "tone-medium";
    case "CONTAINED": case "EXECUTED": case "APPROVED": case "AUTO":
      return "tone-good";
    case "RESOLVED": case "CLOSED": case "COMPLETED":
      return "tone-neutral";
    case "FAILED": case "REJECTED": case "ERROR":
      return "tone-critical";
    case "ROLLED_BACK": case "SKIPPED":
      return "tone-purple";
    default: return "tone-neutral";
  }
}
