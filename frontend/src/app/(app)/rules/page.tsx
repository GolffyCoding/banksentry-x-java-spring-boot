"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, Button, Input, Select, Textarea, EmptyState, Modal, Toast, ConfirmDialog, LoadingState } from "@/components/ui";
import { eventTypeLabel, formatRelative, severityColor, severityLabel } from "@/lib/utils";
import { Plus, Pencil, Trash2, Play, Power } from "lucide-react";

interface Condition { field: string; operator: string; value: string }
interface Rule {
  id: number; name: string; description: string; eventType: string;
  conditions: Condition[]; severity: string; enabled: boolean; priority: number; version: number;
  createdAt: string; updatedAt: string;
}

const OPERATORS = ["eq", "neq", "contains", "not_contains", "gt", "gte", "lt", "lte", "in", "regex"];
const SEVERITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
const EVENT_TYPES = ["*", "financial.transaction", "payment.qr", "payment.card", "auth.login", "api.request", "blockchain.transfer", "cloud.config_change", "network.connection", "ai.tool_call", "aml.transfer"];
const FIELDS = [
  ["amount", "จำนวนเงิน"], ["channel", "ช่องทาง"], ["transactionStatus", "สถานะธุรกรรม"],
  ["riskScore", "คะแนนความเสี่ยง"], ["anomalyScore", "คะแนนความผิดปกติ"], ["threatMatched", "ตรงกับข้อมูลเฝ้าระวัง"],
  ["sourceSystem", "ระบบต้นทาง"], ["ip", "IP Address"],
] as const;
const OPERATOR_LABELS: Record<string, string> = {
  eq: "เท่ากับ", neq: "ไม่เท่ากับ", contains: "มีข้อความ", not_contains: "ไม่มีข้อความ",
  gt: "มากกว่า", gte: "ตั้งแต่ขึ้นไป", lt: "น้อยกว่า", lte: "ไม่เกิน", in: "อยู่ในรายการ", regex: "รูปแบบข้อความ",
};

export default function RulesPage() {
  const [items, setItems] = useState<Rule[]>([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<Rule | null>(null);
  const [showSim, setShowSim] = useState<Rule | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<Rule | null>(null);
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);

  // form state
  const [name, setName] = useState(""); const [desc, setDesc] = useState("");
  const [eventType, setEventType] = useState("financial.transaction");
  const [severity, setSeverity] = useState("MEDIUM"); const [priority, setPriority] = useState(100);
  const [enabled, setEnabled] = useState(true);
  const [conditions, setConditions] = useState<Condition[]>([{ field: "amount", operator: "gte", value: "200000" }]);
  const [simAmount, setSimAmount] = useState("250000");
  const [simChannel, setSimChannel] = useState("mobile");
  const [simStatus, setSimStatus] = useState("completed");
  const [simRisk, setSimRisk] = useState("0.2");
  const [simIp, setSimIp] = useState("10.0.0.12");
  const [simResult, setSimResult] = useState<any>(null);

  async function load() {
    setLoading(true);
    try { setItems(await api.get<Rule[]>("/detection-rules")); } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  function openCreate() {
    setEditing(null);
    setName(""); setDesc(""); setEventType("financial.transaction"); setSeverity("MEDIUM");
    setPriority(100); setEnabled(true);
    setConditions([{ field: "amount", operator: "gte", value: "200000" }]);
    setShowForm(true);
  }
  function openEdit(r: Rule) {
    setEditing(r);
    setName(r.name); setDesc(r.description || ""); setEventType(r.eventType);
    setSeverity(r.severity); setPriority(r.priority); setEnabled(r.enabled);
    setConditions(r.conditions?.length ? r.conditions : [{ field: "", operator: "eq", value: "" }]);
    setShowForm(true);
  }

  async function save() {
    const body = { name, description: desc, eventType, conditions, severity, priority, enabled };
    try {
      if (editing) await api.put(`/detection-rules/${editing.id}`, body);
      else await api.post("/detection-rules", body);
      setShowForm(false);
      setToast({ msg: editing ? "อัปเดตกฎสำเร็จ" : "สร้างกฎสำเร็จ — มีผลทันที", type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  async function toggle(r: Rule) {
    try { await api.post(`/detection-rules/${r.id}/toggle`, { enabled: !r.enabled }); load(); } catch {}
  }
  async function del(r: Rule) {
    setConfirmDelete(r);
  }

  async function removeRule() {
    if (!confirmDelete) return;
    try { await api.del(`/detection-rules/${confirmDelete.id}`); setToast({ msg: "ลบกฎแล้ว", type: "success" }); setConfirmDelete(null); load(); } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  async function simulate() {
    if (!showSim) return;
    try {
      const attrs = { amount: Number(simAmount), channel: simChannel, transactionStatus: simStatus, anomalyScore: Number(simRisk), ip: simIp };
      const r = await api.post(`/detection-rules/${showSim.id}/simulate`, attrs);
      setSimResult(r);
    } catch (e: any) {
      setSimResult({ error: e.message || "ไม่สามารถจำลองกฎได้" });
    }
  }

  return (
    <div>
      <PageHeader
        title="กฎตรวจจับ"
        subtitle="กำหนดเงื่อนไขที่ระบบใช้ตรวจธุรกรรมและเหตุการณ์ โดยไม่ต้องเขียนโค้ด"
        action={<Button onClick={openCreate}><Plus size={14} /> สร้างกฎ</Button>}
      />

      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      <Card className="p-0">
        {loading ? <LoadingState label="กำลังโหลดกฎตรวจจับ" rows={4} /> : items.length === 0 ? <EmptyState title="ยังไม่มีกฎ" subtitle="กดปุ่มด้านบนเพื่อสร้างกฎแรก" /> :
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>ชื่อ</th><th>ประเภทเหตุการณ์</th><th>เงื่อนไข</th><th>ความรุนแรง</th><th>ลำดับ</th><th>เวอร์ชัน</th><th>สถานะ</th><th>แก้ไขล่าสุด</th><th>การจัดการ</th></tr></thead>
              <tbody>
                {items.map((r) => (
                  <tr key={r.id}>
                    <td className="font-medium text-slate-100">{r.name}<div className="text-xs text-slate-400 font-normal">{r.description}</div></td>
                    <td className="text-xs text-slate-300">{eventTypeLabel(r.eventType)}</td>
                    <td className="text-xs text-slate-400">{r.conditions?.length || 0} เงื่อนไข</td>
                    <td><Badge className={severityColor(r.severity)}>{severityLabel(r.severity)}</Badge></td>
                    <td>{r.priority}</td>
                    <td className="text-xs text-slate-400">v{r.version}</td>
                    <td>{r.enabled ? <span className="text-ok text-xs">●</span> : <span className="text-slate-500 text-xs">○</span>}</td>
                    <td className="text-xs text-slate-400">{formatRelative(r.updatedAt)}</td>
                    <td>
                      <div className="flex gap-2">
                        <button type="button" title="ทดลองกฎ" aria-label={`ทดลองกฎ ${r.name}`} onClick={() => { setShowSim(r); setSimResult(null); setSimAmount("250000"); setSimChannel("mobile"); setSimStatus("completed"); setSimRisk("0.2"); setSimIp("10.0.0.12"); }} className="rounded-lg p-2 text-info hover:bg-info/10"><Play size={15} /></button>
                        <button type="button" title={r.enabled ? "ปิดกฎ" : "เปิดกฎ"} aria-label={r.enabled ? "ปิดกฎ" : "เปิดกฎ"} onClick={() => toggle(r)} className="rounded-lg p-2 text-warn hover:bg-warn/10"><Power size={15} /></button>
                        <button type="button" title="แก้ไข" aria-label="แก้ไขกฎ" onClick={() => openEdit(r)} className="rounded-lg p-2 text-slate-400 hover:bg-bg-soft"><Pencil size={15} /></button>
                        <button type="button" title="ลบ" aria-label="ลบกฎ" onClick={() => del(r)} className="rounded-lg p-2 text-danger hover:bg-danger/10"><Trash2 size={15} /></button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
      </Card>

      {/* Create / edit modal */}
      <Modal open={showForm} onClose={() => setShowForm(false)} title={editing ? `แก้ไขกฎ #${editing.id}` : "สร้างกฎการตรวจจับ"} size="lg">
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <Input label="ชื่อกฎ" value={name} onChange={(e) => setName(e.target.value)} />
            <Select label="ประเภทเหตุการณ์" value={eventType} onChange={(e) => setEventType(e.target.value)}>
              {EVENT_TYPES.map((t) => <option key={t} value={t}>{eventTypeLabel(t)}</option>)}
            </Select>
          </div>
          <Textarea label="คำอธิบาย" value={desc} onChange={(e) => setDesc(e.target.value)} />
          <div className="grid grid-cols-3 gap-4">
            <Select label="ความรุนแรง" value={severity} onChange={(e) => setSeverity(e.target.value)}>
              {SEVERITIES.map((s) => <option key={s} value={s}>{severityLabel(s)}</option>)}
            </Select>
            <Input label="ลำดับการตรวจ (เลขน้อยตรวจ ก่อน)" type="number" value={priority} onChange={(e) => setPriority(Number(e.target.value))} />
            <Select label="เปิดใช้งาน" value={String(enabled)} onChange={(e) => setEnabled(e.target.value === "true")}>
              <option value="true">เปิด</option><option value="false">ปิด</option>
            </Select>
          </div>
          <div>
            <div className="flex items-center justify-between mb-2">
              <span className="label">เงื่อนไข (ระบบต้องพบทุกข้อ)</span>
              <Button size="sm" variant="ghost" onClick={() => setConditions([...conditions, { field: "", operator: "eq", value: "" }])}><Plus size={12} /> เพิ่ม</Button>
            </div>
            <div className="space-y-2">
              {conditions.map((c, i) => (
                <div key={i} className="grid grid-cols-12 gap-2 items-center">
                  <select aria-label="ข้อมูลที่ต้องตรวจ" className="input col-span-4" value={c.field} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, field: e.target.value }; setConditions(n); }}>
                    {FIELDS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                    {c.field && !FIELDS.some(([value]) => value === c.field) && <option value={c.field}>{c.field}</option>}
                  </select>
                  <select aria-label="เงื่อนไขเปรียบเทียบ" className="input col-span-3" value={c.operator} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, operator: e.target.value }; setConditions(n); }}>
                    {OPERATORS.map((o) => <option key={o} value={o}>{OPERATOR_LABELS[o]}</option>)}
                  </select>
                  <input aria-label="ค่าที่ใช้เปรียบเทียบ" className="input col-span-4" placeholder="ระบุค่า" value={c.value} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, value: e.target.value }; setConditions(n); }} />
                  <button type="button" aria-label="ลบเงื่อนไข" className="col-span-1 rounded-lg p-2 text-danger hover:bg-danger/10" onClick={() => setConditions(conditions.filter((_, j) => j !== i))}><Trash2 size={14} /></button>
                </div>
              ))}
            </div>
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button onClick={save}>{editing ? "บันทึก" : "สร้างกฎ"}</Button>
          </div>
        </div>
      </Modal>

      <Modal open={!!showSim} onClose={() => setShowSim(null)} title={`ทดลองกฎ: ${showSim?.name || ""}`}>
        <div className="space-y-4">
          <p className="text-sm leading-6 text-slate-500">กรอกตัวอย่างธุรกรรมเพื่อดูว่ากฎนี้จะทำงานหรือไม่ ระบบจะไม่บันทึกหรือส่งเงินจริง</p>
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="จำนวนเงิน (บาท)" type="number" min={0} value={simAmount} onChange={(event) => setSimAmount(event.target.value)} />
            <Select label="ช่องทาง" value={simChannel} onChange={(event) => setSimChannel(event.target.value)}><option value="mobile">โมบายแบงก์กิ้ง</option><option value="web">อินเทอร์เน็ตแบงก์กิ้ง</option><option value="qr">QR</option><option value="branch">สาขา</option><option value="atm">ATM</option><option value="unknown">ไม่ทราบช่องทาง</option></Select>
            <Select label="สถานะธุรกรรม" value={simStatus} onChange={(event) => setSimStatus(event.target.value)}><option value="completed">สำเร็จ</option><option value="pending">รอตรวจสอบ</option><option value="failed">ไม่สำเร็จ</option></Select>
            <Input label="คะแนนความผิดปกติ (0–1)" type="number" min={0} max={1} step="0.01" value={simRisk} onChange={(event) => setSimRisk(event.target.value)} />
            <Input label="IP ต้นทาง" value={simIp} onChange={(event) => setSimIp(event.target.value)} placeholder="10.0.0.12" />
          </div>
          <Button onClick={simulate}><Play size={15} /> ทดลองเงื่อนไข</Button>
          {simResult && <div role="status" className={`rounded-xl border p-4 ${simResult.matched ? "border-emerald-300 bg-emerald-50" : "border-slate-200 bg-bg-soft"}`}>
            {simResult.error ? <p className="text-sm text-danger">{simResult.error}</p> : <><div className="font-semibold text-slate-100">{simResult.matched ? "กฎนี้ทำงานกับตัวอย่างนี้" : "กฎนี้ไม่ทำงานกับตัวอย่างนี้"}</div><p className="mt-1 text-xs text-slate-500">ตรวจแล้ว {simResult.evaluatedConditions} เงื่อนไข · ความรุนแรง {severityLabel(simResult.severity)}</p></>}
          </div>}
        </div>
      </Modal>
      <ConfirmDialog open={!!confirmDelete} onClose={() => setConfirmDelete(null)} onConfirm={removeRule} title="ลบกฎตรวจจับ" message={`ยืนยันลบกฎ “${confirmDelete?.name || ""}”? ระบบจะไม่ใช้กฎนี้กับเหตุการณ์ใหม่`} confirmLabel="ลบกฎ" />
    </div>
  );
}
