"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, Button, Input, Select, Textarea, EmptyState, Modal, Toast, ConfirmDialog } from "@/components/ui";
import { formatRelative, levelColor, responseActionLabel } from "@/lib/utils";
import { Plus, Pencil, Trash2, Power, ShieldAlert } from "lucide-react";

interface Condition { field: string; operator: string; value: string }
interface Policy {
  id: number; name: string; description: string; level: string; actionType: string;
  conditions: Condition[]; autoExecute: boolean; requiresApproval: boolean; enabled: boolean;
  createdAt: string; updatedAt: string;
}

const LEVELS = ["L0", "L1", "L2", "L3", "L4"];
const ACTIONS = ["LOG_OBSERVATION", "ALERT_INCIDENT", "REVOKE_SESSION", "RATE_LIMIT", "DISABLE_API_KEY", "DISABLE_INTEGRATION", "QUARANTINE_ENDPOINT", "ISOLATE_WORKLOAD", "FREEZE_ACCOUNT", "TRANSFER_FUNDS", "DELETE_DATA", "NOTIFY_WEBHOOK"];
const LEVEL_DESC: Record<string, string> = {
  L0: "เฝ้าสังเกตและบันทึกเหตุการณ์ โดยไม่เปลี่ยนแปลงระบบ",
  L1: "แจ้งเตือนเจ้าหน้าที่และเปิดรายการเหตุการณ์",
  L2: "จำกัดคำขอ ยกเลิกเซสชัน หรือแยกระบบทดสอบชั่วคราว",
  L3: "ปิดกุญแจ API ปิดตัวเชื่อมต่อ หรือกักกันปลายทาง",
  L4: "ระงับบัญชี ย้ายเงิน หรือลบข้อมูล ต้องให้เจ้าหน้าที่อนุมัติทุกครั้ง",
};
const POLICY_FIELDS = [["riskLevel", "ระดับความเสี่ยง"], ["riskScore", "คะแนนความเสี่ยง"], ["severity", "ระดับความรุนแรง"], ["status", "สถานะเหตุการณ์"], ["entitiesCount", "จำนวนรายการที่เกี่ยวข้อง"], ["title", "หัวข้อเหตุการณ์"]] as const;
const OPERATORS: Record<string, string> = { eq:"เท่ากับ", neq:"ไม่เท่ากับ", gte:"ตั้งแต่ขึ้นไป", lte:"ไม่เกิน", gt:"มากกว่า", lt:"น้อยกว่า", contains:"มีข้อความ", in:"อยู่ในรายการ" };

export default function PoliciesPage() {
  const [items, setItems] = useState<Policy[]>([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<Policy | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<Policy | null>(null);
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);

  const [name, setName] = useState(""); const [desc, setDesc] = useState("");
  const [level, setLevel] = useState("L1"); const [actionType, setActionType] = useState("ALERT_INCIDENT");
  const [autoExecute, setAutoExecute] = useState(true);
  const [conditions, setConditions] = useState<Condition[]>([{ field: "riskLevel", operator: "gte", value: "HIGH" }]);

  async function load() {
    setLoading(true);
    try { setItems(await api.get<Policy[]>("/response-policies")); } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  function openCreate() {
    setEditing(null);
    setName(""); setDesc(""); setLevel("L1"); setActionType("ALERT_INCIDENT"); setAutoExecute(true);
    setConditions([{ field: "riskLevel", operator: "gte", value: "HIGH" }]);
    setShowForm(true);
  }
  function openEdit(p: Policy) {
    setEditing(p);
    setName(p.name); setDesc(p.description || ""); setLevel(p.level); setActionType(p.actionType);
    setAutoExecute(p.autoExecute);
    setConditions(p.conditions?.length ? p.conditions : []);
    setShowForm(true);
  }

  async function save() {
    const requiresApproval = level === "L4";
    const body = { name, description: desc, level, actionType, conditions, autoExecute, requiresApproval, enabled: true };
    try {
      if (editing) await api.put(`/response-policies/${editing.id}`, body);
      else await api.post("/response-policies", body);
      setShowForm(false);
      setToast({ msg: editing ? "อัปเดตนโยบายสำเร็จ" : "สร้างนโยบายสำเร็จ — มีผลทันที", type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }
  async function toggle(p: Policy) {
    try { await api.post(`/response-policies/${p.id}/toggle`, { enabled: !p.enabled }); load(); } catch {}
  }
  async function del(p: Policy) {
    setConfirmDelete(p);
  }
  async function removePolicy() {
    if (!confirmDelete) return;
    try { await api.del(`/response-policies/${confirmDelete.id}`); setToast({ msg: "ลบนโยบายแล้ว", type: "success" }); setConfirmDelete(null); load(); } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  return (
    <div>
      <PageHeader
        title="นโยบายตอบสนองเหตุการณ์"
        subtitle="กำหนดขั้นตอนที่ระบบทำเมื่อพบเหตุการณ์ พร้อมระดับการอนุมัติที่เหมาะสมกับความเสี่ยง"
        action={<Button onClick={openCreate}><Plus size={14} /> สร้างนโยบาย</Button>}
      />
      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      <Card className="p-0">
        {loading ? <EmptyState title="กำลังโหลด..." /> : items.length === 0 ? <EmptyState title="ยังไม่มีนโยบาย" /> :
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>ชื่อ</th><th>ระดับ</th><th>การตอบสนอง</th><th>ทำงานอัตโนมัติ</th><th>การอนุมัติ</th><th>สถานะ</th><th>อัปเดต</th><th>การจัดการ</th></tr></thead>
              <tbody>
                {items.map((p) => (
                  <tr key={p.id}>
                    <td className="font-medium text-slate-100">{p.name}<div className="text-xs text-slate-400 font-normal">{p.description}</div></td>
                    <td><Badge className={levelColor(p.level)}>{p.level}</Badge></td>
                    <td className="text-xs text-slate-300">{responseActionLabel(p.actionType)}</td>
                    <td>{p.autoExecute ? <span className="text-ok text-xs">✓</span> : <span className="text-slate-500 text-xs">—</span>}</td>
                    <td>{p.requiresApproval ? <Badge className="bg-warn/20 text-warn border-warn/40">จำเป็น</Badge> : <span className="text-slate-500 text-xs">ไม่</span>}</td>
                    <td>{p.enabled ? <span className="text-ok text-xs">●</span> : <span className="text-slate-500 text-xs">○</span>}</td>
                    <td className="text-xs text-slate-400">{formatRelative(p.updatedAt)}</td>
                    <td>
                      <div className="flex gap-2">
                        <button title="เปิด/ปิด" onClick={() => toggle(p)} className="text-warn hover:scale-110"><Power size={15} /></button>
                        <button title="แก้ไข" onClick={() => openEdit(p)} className="text-slate-300 hover:scale-110"><Pencil size={15} /></button>
                        <button title="ลบ" onClick={() => del(p)} className="text-danger hover:scale-110"><Trash2 size={15} /></button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
      </Card>

      <Modal open={showForm} onClose={() => setShowForm(false)} title={editing ? `แก้ไขนโยบาย #${editing.id}` : "สร้างนโยบายตอบสนอง"} size="lg">
        <div className="space-y-4">
          <Input label="ชื่อนโยบาย" value={name} onChange={(e) => setName(e.target.value)} />
          <Textarea label="คำอธิบาย" value={desc} onChange={(e) => setDesc(e.target.value)} />
          <div className="grid grid-cols-2 gap-4">
            <Select label="ระดับผลกระทบ" value={level} onChange={(e) => setLevel(e.target.value)}>
              {LEVELS.map((l) => <option key={l} value={l}>{l} · {LEVEL_DESC[l].split(" ").slice(0, 3).join(" ")}</option>)}
            </Select>
            <Select label="การตอบสนองของระบบ" value={actionType} onChange={(e) => setActionType(e.target.value)}>
              {ACTIONS.map((a) => <option key={a} value={a}>{responseActionLabel(a)}</option>)}
            </Select>
          </div>
          <div className="bg-bg-soft border border-bg-border rounded-lg p-3 text-xs text-slate-300">
            <ShieldAlert className="inline text-warn" size={14} /> {LEVEL_DESC[level]}
          </div>
          {level !== "L4" && (
            <Select label="Auto Execute (L0-L3)" value={String(autoExecute)} onChange={(e) => setAutoExecute(e.target.value === "true")}>
              <option value="true">อัตโนมัติ (เมื่อ policy match)</option>
              <option value="false">เก็บไว้รอ analyst พิจารณา</option>
            </Select>
          )}
          {level === "L4" && (
            <div className="text-xs text-warn bg-warn/10 border border-warn/30 rounded p-2">
              L4 บังคับให้ต้องมี Human Approval เสมอ — ไม่สามารถตั้ง autoExecute ได้ (AI ไม่มีสิทธิ์ bypass)
            </div>
          )}
          <div>
            <div className="flex items-center justify-between mb-2">
              <span className="label">เงื่อนไขที่จะเริ่มนโยบาย (ระบบต้องพบทุกข้อ)</span>
              <Button size="sm" variant="ghost" onClick={() => setConditions([...conditions, { field: "", operator: "eq", value: "" }])}><Plus size={12} /> เพิ่ม</Button>
            </div>
            <div className="space-y-2">
              {conditions.map((c, i) => (
                <div key={i} className="grid grid-cols-12 gap-2 items-center">
                  <select aria-label="ข้อมูลเหตุการณ์ที่ใช้ตรวจ" className="input col-span-5" value={c.field} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, field: e.target.value }; setConditions(n); }}>
                    {POLICY_FIELDS.map(([field, label]) => <option key={field} value={field}>{label}</option>)}
                    {c.field && !POLICY_FIELDS.some(([field]) => field === c.field) && <option value={c.field}>{c.field}</option>}
                  </select>
                  <select className="input col-span-3" value={c.operator} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, operator: e.target.value }; setConditions(n); }}>
                    {Object.entries(OPERATORS).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
                  </select>
                  {c.field === "riskLevel" ? <select aria-label="ระดับความเสี่ยงที่ใช้เปรียบเทียบ" className="input col-span-3" value={c.value} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, value: e.target.value }; setConditions(n); }}><option value="LOW">ต่ำ</option><option value="MEDIUM">ปานกลาง</option><option value="HIGH">สูง</option><option value="CRITICAL">วิกฤต</option></select> : <input aria-label="ค่าที่ใช้เปรียบเทียบ" className="input col-span-3" placeholder="ระบุค่า" value={c.value} onChange={(e) => { const n = [...conditions]; n[i] = { ...c, value: e.target.value }; setConditions(n); }} />}
                  <button type="button" aria-label="ลบเงื่อนไข" className="col-span-1 cursor-pointer rounded p-2 text-danger hover:bg-danger/10" onClick={() => setConditions(conditions.filter((_, j) => j !== i))}><Trash2 size={14} /></button>
                </div>
              ))}
            </div>
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button onClick={save}>{editing ? "บันทึก" : "สร้างนโยบาย"}</Button>
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={!!confirmDelete} onClose={() => setConfirmDelete(null)} onConfirm={removePolicy} title="ลบนโยบายตอบสนอง" message={`ยืนยันลบนโยบาย “${confirmDelete?.name || ""}”? กฎนี้จะหยุดมีผลกับเหตุการณ์ใหม่`} confirmLabel="ลบนโยบาย" />
    </div>
  );
}
