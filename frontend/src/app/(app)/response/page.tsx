"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, CardHeader, Badge, Button, PageHeader, EmptyState, Toast, ConfirmDialog, LoadingState } from "@/components/ui";
import { formatRelative, levelColor, statusColor, statusLabel, responseActionLabel } from "@/lib/utils";
import { ShieldOff, ShieldCheck, Power, Loader2, Activity, AlertTriangle } from "lucide-react";

interface ActionDto {
  id: number; actionType: string; level: string; targetResource: string;
  reasonCodes: string[]; riskLevel: string; approvalState: string; executionState: string;
  requestedBy: string; createdAt: string; executedAt: string | null; verifiedAt: string | null;
}
interface Page<T> { items: T[]; meta: { total: number; page: number; size: number; totalPages: number } }
interface Status { killSwitch: boolean; simulatorEnabled: boolean; simulatorIntervalMs: number; eventsGenerated: number; eventsProcessed: number; timestamp: string }
interface Policy { id: number; name: string; level: string; actionType: string; enabled: boolean; requiresApproval: boolean }
interface Overview { activePolicies: number; autonomousActions: number; approvalActions: number; rejectedActions: number; rollbackActions: number; executionFailures: number }

export default function ResponseConsolePage() {
  const [status, setStatus] = useState<Status | null>(null);
  const [policies, setPolicies] = useState<Policy[]>([]);
  const [overview, setOverview] = useState<Overview | null>(null);
  const [items, setItems] = useState<ActionDto[]>([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState<string | null>(null);
  const [showKillConfirm, setShowKillConfirm] = useState(false);
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);

  async function loadStatus() {
    try {
      const [runtime, activePolicies, securityOverview] = await Promise.all([
        api.get<Status>("/admin/status"), api.get<Policy[]>("/response-policies"), api.get<Overview>("/dashboard/security-overview"),
      ]);
      setStatus(runtime); setPolicies(activePolicies.filter((policy) => policy.enabled)); setOverview(securityOverview);
    } catch {}
  }
  async function loadActions(p = 0) {
    setLoading(true);
    try {
      const r = await api.get<Page<ActionDto>>(`/response-actions?page=${p}&size=30`);
      setItems(r.items || []); setPage(r.meta.page);
    } catch {} finally { setLoading(false); }
  }
  useEffect(() => {
    loadStatus(); loadActions(0);
    const t = setInterval(() => { loadStatus(); loadActions(page); }, 8000);
    return () => clearInterval(t);
  }, [page]);

  async function toggleKill() {
    if (!status) return;
    setBusy("kill");
    try {
      const r = await api.post<{ killSwitch: boolean }>("/admin/kill-switch", { enabled: !status.killSwitch });
      setToast({ msg: r.killSwitch ? "Kill Switch ถูกเปิด — หยุดการตอบสนองอัตโนมัติทั้งหมด" : "Kill Switch ถูกปิด — การตอบสนองอัตโนมัติกลับมาทำงาน", type: r.killSwitch ? "error" : "success" });
      loadStatus();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); } finally { setBusy(null); }
  }

  async function toggleSim() {
    if (!status) return;
    setBusy("sim");
    try {
      await api.post("/admin/simulator", { enabled: !status.simulatorEnabled });
      setToast({ msg: status.simulatorEnabled ? "ปิด event simulator" : "เปิด event simulator", type: "success" });
      loadStatus();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); } finally { setBusy(null); }
  }

  async function act(id: number, kind: "approve" | "reject" | "verify" | "rollback") {
    try {
      if (kind === "approve") await api.post(`/response-actions/${id}/approve`, { approved: true });
      if (kind === "reject") await api.post(`/response-actions/${id}/approve`, { approved: false, reason: "rejected" });
      if (kind === "verify") await api.post(`/response-actions/${id}/verify`);
      if (kind === "rollback") await api.post(`/response-actions/${id}/rollback`);
      setToast({ msg: `ดำเนินการ ${kind} สำเร็จ`, type: "success" });
      loadActions(page);
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  const pending = items.filter((a) => a.approvalState === "PENDING");
  const failed = items.filter((a) => a.executionState === "FAILED");

  return (
    <div>
      <PageHeader
        title="คอนโซลตอบสนองอัตโนมัติ"
        subtitle="ควบคุมการตอบสนองอัตโนมัติ ตรวจสอบรายการที่รออนุมัติ และดูประวัติการดำเนินการ"
      />
      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      {/* Kill switch + status */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 mb-4">
        <Card className={status?.killSwitch ? "border-danger/50 bg-danger/5" : ""}>
          <CardHeader title="Kill Switch" subtitle="หยุดการตอบสนองอัตโนมัติทั้งหมดทันที" />
          {status ? (
            <div className="flex flex-col items-center text-center py-4">
              <button
                onClick={() => setShowKillConfirm(true)}
                disabled={busy === "kill"}
                className={`w-20 h-20 rounded-full flex items-center justify-center border-2 transition-all ${
                  status.killSwitch ? "border-danger bg-danger/20 text-danger" : "border-ok bg-ok/15 text-ok hover:bg-ok/25"
                }`}
              >
                {busy === "kill" ? <Loader2 className="animate-spin" size={28} /> :
                  status.killSwitch ? <ShieldOff size={32} /> : <ShieldCheck size={32} />}
              </button>
              <div className={`mt-3 text-sm font-semibold ${status.killSwitch ? "text-danger" : "text-ok"}`}>
                {status.killSwitch ? "เปิดอยู่ — หยุดทำงาน" : "ปิดอยู่ — ระบบทำงานปกติ"}
              </div>
              <p className="text-[10px] text-slate-500 mt-1">เมื่อ Kill Switch ทำงาน event ยังถูกประมวลผลเพื่อบันทึก แต่ไม่มี action ใดถูก execute</p>
            </div>
          ) : <LoadingState label="กำลังโหลดสถานะการตอบสนอง" rows={3} />}
        </Card>

        <Card>
          <CardHeader title="สถานะระบบ" subtitle="เครื่องจำลองเหตุการณ์และกฎตรวจจับ" />
          {status ? (
            <div className="space-y-3">
              <Row label="Simulator" value={status.simulatorEnabled ? "เปิด" : "ปิด"} ok={status.simulatorEnabled} />
              <Row label="เหตุการณ์ที่สร้าง" value={String(status.eventsGenerated)} />
              <Row label="เหตุการณ์ที่ตรวจแล้ว" value={String(status.eventsProcessed)} />
              <Row label="ช่วงเวลาสร้างเหตุการณ์" value={`${status.simulatorIntervalMs} มิลลิวินาที`} />
              <Button size="sm" variant="secondary" onClick={toggleSim} disabled={busy === "sim"} className="mt-2">
                <Power size={14} /> {status.simulatorEnabled ? "ปิด simulator" : "เปิด simulator"}
              </Button>
            </div>
          ) : <LoadingState label="กำลังโหลดสถานะระบบ" rows={3} />}
        </Card>

        <Card>
          <CardHeader title="สถานะการอนุมัติ" subtitle="Action ที่รอ Human Approval" />
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-sm text-slate-300">รออนุมัติ (L4)</span>
              <Badge className="bg-warn/20 text-warn border-warn/40">{pending.length}</Badge>
            </div>
            <div className="flex items-center justify-between">
              <span className="text-sm text-slate-300">ล้มเหลว</span>
              <Badge className="bg-danger/20 text-danger border-danger/40">{failed.length}</Badge>
            </div>
            <div className="text-[10px] text-slate-500 mt-3">
              L4 (ระงับบัญชี / ย้ายเงิน / ลบข้อมูล) ต้องได้รับอนุมัติจากมนุษย์เสมอ — AI ไม่มีสิทธิ์ bypass ข้อจำกัดนี้
            </div>
          </div>
        </Card>
      </div>

      {/* Pending approvals */}
      {overview && <div className="mb-4 grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-6">
        <ResponseMetric label="นโยบายที่ทำงาน" value={overview.activePolicies} />
        <ResponseMetric label="ดำเนินการแล้ว" value={overview.autonomousActions} />
        <ResponseMetric label="รออนุมัติ" value={overview.approvalActions} />
        <ResponseMetric label="ถูกปฏิเสธ" value={overview.rejectedActions} />
        <ResponseMetric label="ย้อนกลับแล้ว" value={overview.rollbackActions} />
        <ResponseMetric label="ดำเนินการล้มเหลว" value={overview.executionFailures} />
      </div>}

      <Card className="mb-4">
        <CardHeader title="นโยบายที่กำลังทำงาน" subtitle="ระบบประเมินนโยบายที่เปิดใช้งานเมื่อเกิด incident" />
        {policies.length === 0 ? <EmptyState title="ไม่มีนโยบายที่เปิดใช้" /> : <div className="grid gap-2 md:grid-cols-2">{policies.map((policy) => <div key={policy.id} className="flex items-center justify-between gap-3 rounded-lg bg-bg-soft p-3"><div><p className="text-sm font-medium text-slate-200">{policy.name}</p><p className="mt-1 text-xs text-slate-500">{responseActionLabel(policy.actionType)} · {policy.requiresApproval ? "ต้องอนุมัติก่อน" : "ตามการตั้งค่าการทำงาน"}</p></div><Badge className={levelColor(policy.level)}>{policy.level}</Badge></div>)}</div>}
      </Card>

      {pending.length > 0 && (
        <Card className="mb-4 border-warn/40">
          <CardHeader title="รอการอนุมัติ" subtitle="Action ระดับ L4 ที่รอ Human Approval" action={<AlertTriangle className="text-warn" size={18} />} />
          <div className="space-y-2">
            {pending.map((a) => (
              <div key={a.id} className="flex items-center justify-between bg-bg-soft rounded-lg p-3">
                <div>
                  <div className="text-sm text-slate-100">{a.actionType} <Badge className={levelColor(a.level) + " ml-2"}>{a.level}</Badge></div>
                  <div className="text-xs text-slate-400">{a.targetResource} · {a.reasonCodes?.join(", ") || "—"}</div>
                </div>
                <div className="flex gap-2">
                  <Button size="sm" variant="danger" onClick={() => act(a.id, "reject")}>ปฏิเสธ</Button>
                  <Button size="sm" onClick={() => act(a.id, "approve")}>อนุมัติ</Button>
                </div>
              </div>
            ))}
          </div>
        </Card>
      )}

      {/* Action history */}
      <Card className="p-0">
        <CardHeader title="ประวัติการกระทำอัตโนมัติ" subtitle="Action ทั้งหมดที่ Rule Engine และ Response Engine สร้างขึ้น" />
        {loading && items.length === 0 ? <EmptyState title="กำลังโหลด..." /> : items.length === 0 ? <EmptyState title="ยังไม่มี action" /> :
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>การตอบสนอง</th><th>ระดับ</th><th>รายการเป้าหมาย</th><th>การอนุมัติ</th><th>ผลการดำเนินการ</th><th>ผลยืนยัน</th><th>ผู้ดำเนินการ</th><th>เวลา</th><th>การจัดการ</th></tr></thead>
              <tbody>
                {items.map((a) => (
                  <tr key={a.id}>
                    <td className="font-medium">{responseActionLabel(a.actionType)}</td>
                    <td><Badge className={levelColor(a.level)}>{a.level}</Badge></td>
                    <td className="text-xs text-slate-300 max-w-xs truncate">{a.targetResource || "—"}</td>
                    <td><Badge className={statusColor(a.approvalState)}>{statusLabel(a.approvalState)}</Badge></td>
                    <td><Badge className={statusColor(a.executionState)}>{statusLabel(a.executionState)}</Badge></td>
                    <td><Badge className={statusColor(a.verifiedAt ? "COMPLETED" : "PENDING")}>{a.verifiedAt ? "ตรวจสอบแล้ว" : "รอยืนยัน"}</Badge></td>
                    <td className="text-xs text-slate-400">{a.requestedBy}</td>
                    <td className="text-xs text-slate-400">{formatRelative(a.createdAt)}</td>
                    <td>
                      <div className="flex gap-1">
                        {a.approvalState === "PENDING" && <>
                          <button title="อนุมัติ" onClick={() => act(a.id, "approve")} className="text-ok hover:scale-110">✓</button>
                          <button title="ปฏิเสธ" onClick={() => act(a.id, "reject")} className="text-danger hover:scale-110">✕</button>
                        </>}
                        {a.executionState === "EXECUTED" && !a.verifiedAt && <button type="button" title="ยืนยันผล" aria-label="ยืนยันผลการดำเนินการ" onClick={() => act(a.id, "verify")} className="cursor-pointer text-ok hover:scale-110">✓</button>}
                        {a.executionState === "EXECUTED" && <button title="Rollback" onClick={() => act(a.id, "rollback")} className="text-purple-400 hover:scale-110">↺</button>}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
        <div className="flex items-center justify-between px-4 py-3 border-t border-bg-border text-xs text-slate-400">
          <div className="flex items-center gap-2"><Activity size={12} /> รีเฟรชทุก 8 วินาที</div>
          <div className="flex gap-2">
            <Button size="sm" variant="ghost" disabled={page === 0} onClick={() => loadActions(page - 1)}>ก่อนหน้า</Button>
            <span className="px-3 py-1.5">หน้า {page + 1}</span>
            <Button size="sm" variant="ghost" onClick={() => loadActions(page + 1)}>ถัดไป</Button>
          </div>
        </div>
      </Card>
      <ConfirmDialog
        open={showKillConfirm}
        onClose={() => setShowKillConfirm(false)}
        onConfirm={toggleKill}
        title={status?.killSwitch ? "กลับมาเปิดการตอบสนองอัตโนมัติ?" : "หยุดการตอบสนองอัตโนมัติ?"}
        message={status?.killSwitch ? "ระบบจะกลับมาดำเนินการตามนโยบายที่กำหนดไว้โดยอัตโนมัติ." : "ระบบจะหยุดการตอบสนองอัตโนมัติทั้งหมดทันที เหตุการณ์จะยังถูกบันทึกเพื่อการตรวจสอบ."}
        confirmLabel={status?.killSwitch ? "เปิดการตอบสนองอีกครั้ง" : "หยุดการตอบสนอง"}
        danger={!status?.killSwitch}
      />
    </div>
  );
}

function Row({ label, value, ok }: { label: string; value: string; ok?: boolean }) {
  return (
    <div className="flex items-center justify-between text-sm">
      <span className="text-slate-400">{label}</span>
      <span className={ok === true ? "text-ok font-semibold" : ok === false ? "text-danger font-semibold" : "text-slate-100 font-medium"}>{value}</span>
    </div>
  );
}

function ResponseMetric({ label, value }: { label: string; value: number }) {
  return <Card className="p-4"><div className="text-2xl font-semibold text-slate-100">{value.toLocaleString("th-TH")}</div><div className="mt-1 text-xs text-slate-500">{label}</div></Card>;
}
