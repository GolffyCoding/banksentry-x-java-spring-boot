"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, Button, EmptyState, Modal, LoadingState } from "@/components/ui";
import { formatDateTime, statusLabel } from "@/lib/utils";

interface Audit { id: number; tenantId: number | null; actor: string; action: string; resourceType: string; resourceId: string; details: any; timestamp: string; hash: string }
interface Page<T> { items: T[]; meta: { total: number; page: number; size: number; totalPages: number } }

export default function AuditPage() {
  const [items, setItems] = useState<Audit[]>([]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [selected, setSelected] = useState<Audit | null>(null);

  async function load(p = 0) {
    setLoading(true);
    try {
      const r = await api.get<Page<Audit>>(`/audit-events?page=${p}&size=50`);
      setItems(r.items || []); setTotal(r.meta.total); setPage(r.meta.page);
    } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(0); }, []);

  function actionColor(a: string): string {
    if (a.includes("DELETE")) return "tone-critical";
    if (a.includes("CREATE")) return "tone-good";
    if (a.includes("UPDATE") || a.includes("TOGGLE")) return "tone-medium";
    if (a.includes("LOGIN")) return "tone-low";
    if (a.includes("KILL_SWITCH")) return "tone-purple";
    return "tone-neutral";
  }
  function actionLabel(a: string): string {
    const labels: Record<string, string> = { USER_CREATE:"เพิ่มบัญชีผู้ใช้", USER_UPDATE:"แก้ไขบัญชีผู้ใช้", USER_DELETE:"ลบบัญชีผู้ใช้", PROFILE_UPDATE:"แก้ไขโปรไฟล์", PASSWORD_CHANGE:"เปลี่ยนรหัสผ่าน", KILL_SWITCH_ENABLE:"หยุดระบบตอบสนอง", KILL_SWITCH_DISABLE:"เปิดระบบตอบสนอง", CONNECTOR_TEST:"ทดสอบตัวเชื่อมต่อ", CONNECTOR_CREATE:"เพิ่มตัวเชื่อมต่อ", CONNECTOR_UPDATE:"แก้ไขตัวเชื่อมต่อ", CONNECTOR_DELETE:"ลบตัวเชื่อมต่อ" };
    return labels[a] || a.replaceAll("_", " ");
  }

  return (
    <div>
      <PageHeader title="ประวัติการใช้งานและตรวจสอบ" subtitle="บันทึกการดำเนินการในระบบ พร้อมรหัสตรวจสอบความถูกต้องของข้อมูล" />
      <Card className="p-0">
        {loading && items.length === 0 ? <EmptyState title="กำลังโหลด..." /> :
         items.length === 0 ? <EmptyState title="ยังไม่มีบันทึก" /> :
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>เวลา</th><th>ผู้ดำเนินการ</th><th>รายการ</th><th>ส่วนงาน</th><th>รหัส</th><th>รายละเอียด</th><th>รหัสตรวจสอบ</th></tr></thead>
              <tbody>
                {items.map((a) => (
                  <tr key={a.id}>
                    <td className="text-xs text-slate-400 whitespace-nowrap">{formatDateTime(a.timestamp)}</td>
                    <td className="font-medium text-slate-200">{a.actor}</td>
                    <td><Badge className={actionColor(a.action)}>{actionLabel(a.action)}</Badge></td>
                    <td className="text-xs text-slate-300">{a.resourceType || "—"}</td>
                    <td className="text-xs font-mono text-slate-400">{a.resourceId || "—"}</td>
                    <td><Button size="sm" variant="ghost" onClick={() => setSelected(a)}>ดูรายละเอียด</Button></td>
                    <td className="text-[10px] font-mono text-slate-500 truncate max-w-[120px]" title={a.hash || ""}>{a.hash || "—"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
        <div className="flex items-center justify-between px-4 py-3 border-t border-bg-border text-xs text-slate-400">
          <span>ทั้งหมด {total} รายการ</span>
          <div className="flex gap-2">
            <Button size="sm" variant="ghost" disabled={page === 0} onClick={() => load(page - 1)}>ก่อนหน้า</Button>
            <span className="px-3 py-1.5">หน้า {page + 1}</span>
            <Button size="sm" variant="ghost" onClick={() => load(page + 1)}>ถัดไป</Button>
          </div>
        </div>
      </Card>
      <Modal open={!!selected} onClose={() => setSelected(null)} title={`รายละเอียดบันทึก #${selected?.id || ""}`} size="md">
        {selected && <div className="space-y-4">
          <dl className="grid gap-3 sm:grid-cols-2 text-sm">
            <AuditField label="วันและเวลา" value={formatDateTime(selected.timestamp)} />
            <AuditField label="ผู้ดำเนินการ" value={selected.actor} />
            <AuditField label="รายการดำเนินการ" value={selected.action} />
            <AuditField label="ส่วนงานในระบบ" value={selected.resourceType || "ไม่ระบุ"} />
            <AuditField label="รหัสรายการ" value={selected.resourceId || "ไม่ระบุ"} />
          </dl>
          <div><h3 className="label">ข้อมูลเพิ่มเติม</h3>
            {selected.details && Object.keys(selected.details).length ? <dl className="space-y-2 rounded-lg bg-bg-soft p-3">
              {Object.entries(selected.details).map(([key, value]) => <div key={key} className="grid grid-cols-[9rem_1fr] gap-3 border-b border-bg-border/60 pb-2 last:border-0 last:pb-0 text-sm"><dt className="text-slate-500">{auditKeyLabel(key)}</dt><dd className="break-words text-slate-200">{formatAuditValue(value)}</dd></div>)}
            </dl> : <p className="text-sm text-slate-500">ไม่มีรายละเอียดเพิ่มเติม</p>}
          </div>
          <div><h3 className="label">รหัสตรวจสอบความถูกต้อง SHA-256</h3><p className="break-all rounded-lg bg-bg-soft p-3 font-mono text-xs text-slate-400">{selected.hash || "ไม่ระบุ"}</p></div>
        </div>}
      </Modal>
    </div>
  );
}

function AuditField({ label, value }: { label: string; value: string }) {
  return <div><dt className="label">{label}</dt><dd className="break-words font-medium text-slate-200">{value}</dd></div>;
}

function auditKeyLabel(key: string): string {
  const labels: Record<string, string> = { username: "ชื่อผู้ใช้", role: "บทบาท", enabled: "สถานะเปิดใช้", status: "สถานะ", name: "ชื่อรายการ", id: "รหัสรายการ", reason: "เหตุผล", tenantId: "รหัสธนาคาร", count: "จำนวนรายการ" };
  return labels[key] || key.replace(/([A-Z])/g, " $1").replaceAll("_", " ");
}

function formatAuditValue(value: unknown): string {
  if (typeof value === "boolean") return value ? "เปิดใช้งาน" : "ปิดใช้งาน";
  if (value == null) return "ไม่ระบุ";
  if (Array.isArray(value)) return value.map(String).join(", ") || "ไม่มีรายการ";
  if (typeof value === "object") return "มีรายละเอียดประกอบ";
  return statusLabel(String(value));
}
