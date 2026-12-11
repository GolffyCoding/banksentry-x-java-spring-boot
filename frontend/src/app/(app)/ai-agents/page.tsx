"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, Button, Input, Select, Textarea, EmptyState, Modal, Toast, ConfirmDialog } from "@/components/ui";
import { formatRelative, statusColor } from "@/lib/utils";
import { Plus, Pencil, Trash2, Power, Bot } from "lucide-react";

interface Agent {
  id: number; name: string; role: string; purpose: string;
  toolAllowlist: string[]; tokenBudget: number; timeoutSec: number; maxSteps: number;
  modelVersion: string; promptVersion: string; enabled: boolean;
  createdAt: string; updatedAt: string;
}

const ROLES = ["SECURITY_ANALYST", "FRAUD_ANALYST", "AML_ANALYST", "BLOCKCHAIN_ANALYST", "INCIDENT_INVESTIGATOR", "VULN_ANALYST", "RESPONSE_PLANNER", "COMPLIANCE_ASSISTANT"];
const ALL_TOOLS = ["evidence.read", "evidence.write", "incident.read", "incident.update", "threatintel.lookup", "policy.read", "policy.evaluate", "action.execute"];
const ROLE_LABELS: Record<string, string> = { SECURITY_ANALYST:"เจ้าหน้าที่วิเคราะห์ความปลอดภัย", FRAUD_ANALYST:"เจ้าหน้าที่ตรวจจับทุจริต", AML_ANALYST:"เจ้าหน้าที่วิเคราะห์ AML", BLOCKCHAIN_ANALYST:"เจ้าหน้าที่วิเคราะห์สินทรัพย์ดิจิทัล", INCIDENT_INVESTIGATOR:"เจ้าหน้าที่สืบสวนเหตุการณ์", VULN_ANALYST:"เจ้าหน้าที่วิเคราะห์ช่องโหว่", RESPONSE_PLANNER:"ผู้ช่วยวางแผนการตอบสนอง", COMPLIANCE_ASSISTANT:"ผู้ช่วยกำกับดูแล" };
const TOOL_LABELS: Record<string, string> = { "evidence.read":"อ่านหลักฐาน", "evidence.write":"เพิ่มหลักฐาน", "incident.read":"อ่านเหตุการณ์", "incident.update":"แก้ไขเหตุการณ์", "threatintel.lookup":"ค้นข้อมูลเฝ้าระวัง", "policy.read":"อ่านนโยบาย", "policy.evaluate":"ประเมินนโยบาย", "action.execute":"สั่งดำเนินการ" };

export default function AgentsPage() {
  const [items, setItems] = useState<Agent[]>([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<Agent | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<Agent | null>(null);
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);

  const [name, setName] = useState(""); const [role, setRole] = useState("SECURITY_ANALYST");
  const [purpose, setPurpose] = useState(""); const [tools, setTools] = useState<string[]>(["evidence.read", "incident.read"]);
  const [tokenBudget, setTokenBudget] = useState(4096); const [timeoutSec, setTimeoutSec] = useState(30);
  const [maxSteps, setMaxSteps] = useState(6); const [modelVersion, setModelVersion] = useState("mock-v1");
  const [promptVersion, setPromptVersion] = useState("v1"); const [enabled, setEnabled] = useState(true);

  async function load() {
    setLoading(true);
    try { setItems(await api.get<Agent[]>("/ai-agents")); } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  function openCreate() {
    setEditing(null);
    setName(""); setRole("SECURITY_ANALYST"); setPurpose(""); setTools(["evidence.read", "incident.read"]);
    setTokenBudget(4096); setTimeoutSec(30); setMaxSteps(6); setModelVersion("mock-v1"); setPromptVersion("v1"); setEnabled(true);
    setShowForm(true);
  }
  function openEdit(a: Agent) {
    setEditing(a);
    setName(a.name); setRole(a.role); setPurpose(a.purpose || ""); setTools(a.toolAllowlist || []);
    setTokenBudget(a.tokenBudget); setTimeoutSec(a.timeoutSec); setMaxSteps(a.maxSteps);
    setModelVersion(a.modelVersion); setPromptVersion(a.promptVersion); setEnabled(a.enabled);
    setShowForm(true);
  }

  async function save() {
    const body = { name, role, purpose, toolAllowlist: tools, tokenBudget, timeoutSec, maxSteps, modelVersion, promptVersion, enabled };
    try {
      if (editing) await api.put(`/ai-agents/${editing.id}`, body);
      else await api.post("/ai-agents", body);
      setShowForm(false);
      setToast({ msg: editing ? "อัปเดต agent แล้ว" : "สร้าง agent แล้ว", type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }
  async function toggle(a: Agent) {
    try { await api.post(`/ai-agents/${a.id}/toggle`, { enabled: !a.enabled }); load(); } catch {}
  }
  async function del(a: Agent) {
    setConfirmDelete(a);
  }
  async function removeAgent() {
    if (!confirmDelete) return;
    try { await api.del(`/ai-agents/${confirmDelete.id}`); setToast({ msg: "ลบผู้ช่วยวิเคราะห์แล้ว", type: "success" }); setConfirmDelete(null); load(); } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  function toggleTool(t: string) {
    setTools(tools.includes(t) ? tools.filter((x) => x !== t) : [...tools, t]);
  }

  return (
    <div>
      <PageHeader
        title="ผู้ช่วยวิเคราะห์ AI"
        subtitle="กำหนดหน้าที่ ข้อมูลที่เข้าถึงได้ และขอบเขตการวิเคราะห์ของผู้ช่วยแต่ละประเภท"
        action={<Button onClick={openCreate}><Plus size={14} /> เพิ่มผู้ช่วยวิเคราะห์</Button>}
      />
      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {loading ? <Card><EmptyState title="กำลังโหลด..." /></Card> :
         items.length === 0 ? <Card><EmptyState title="ยังไม่มีผู้ช่วยวิเคราะห์" /></Card> :
          items.map((a) => (
            <Card key={a.id}>
              <div className="flex items-start justify-between mb-2">
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-lg bg-brand/15 border border-brand/30 flex items-center justify-center">
                    <Bot className="text-brand-light" size={20} />
                  </div>
                  <div>
                    <div className="text-sm font-semibold text-slate-100">{a.name}</div>
                    <div className="text-xs text-slate-400">{ROLE_LABELS[a.role] || a.role}</div>
                  </div>
                </div>
                <Badge className={statusColor(a.enabled ? "EXECUTED" : "CLOSED")}>{a.enabled ? "เปิด" : "ปิด"}</Badge>
              </div>
              <p className="text-xs text-slate-400 mb-3">{a.purpose}</p>
              <div className="text-xs text-slate-400 mb-1">สิทธิ์ข้อมูล ({a.toolAllowlist.length})</div>
              <div className="flex flex-wrap gap-1 mb-3">
                {a.toolAllowlist.map((t) => <span key={t} className="badge bg-bg-soft text-slate-300 border-bg-border text-[10px]">{TOOL_LABELS[t] || t}</span>)}
              </div>
              <div className="grid grid-cols-3 gap-2 text-xs text-slate-400 mb-3">
                <div>หน่วยประมวลผล: <span className="text-slate-200">{a.tokenBudget}</span></div>
                <div>เวลาสูงสุด: <span className="text-slate-200">{a.timeoutSec} วินาที</span></div>
                <div>ขั้นตอนสูงสุด: <span className="text-slate-200">{a.maxSteps}</span></div>
              </div>
              <div className="text-[10px] text-slate-500 mb-3">รุ่นโมเดล {a.modelVersion} · รุ่นคำสั่ง {a.promptVersion} · {formatRelative(a.updatedAt)}</div>
              <div className="flex gap-2">
                <Button size="sm" variant="ghost" onClick={() => toggle(a)}><Power size={12} /></Button>
                <Button size="sm" variant="ghost" onClick={() => openEdit(a)}><Pencil size={12} /></Button>
                <Button size="sm" variant="ghost" onClick={() => del(a)}><Trash2 size={12} /></Button>
              </div>
            </Card>
          ))
        }
      </div>

      <Modal open={showForm} onClose={() => setShowForm(false)} title={editing ? `แก้ไขผู้ช่วยวิเคราะห์ #${editing.id}` : "เพิ่มผู้ช่วยวิเคราะห์ AI"} size="lg">
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <Input label="ชื่อ" value={name} onChange={(e) => setName(e.target.value)} />
            <Select label="หน้าที่หลัก" value={role} onChange={(e) => setRole(e.target.value)}>
              {ROLES.map((r) => <option key={r} value={r}>{ROLE_LABELS[r]}</option>)}
            </Select>
          </div>
          <Textarea label="วัตถุประสงค์" value={purpose} onChange={(e) => setPurpose(e.target.value)} rows={2} />
          <div>
            <span className="label">ข้อมูลและงานที่อนุญาตให้เข้าถึง</span>
            <div className="grid grid-cols-2 gap-2">
              {ALL_TOOLS.map((t) => (
                <label key={t} className="flex items-center gap-2 text-xs text-slate-300 bg-bg-soft rounded p-2 border border-bg-border">
                  <input type="checkbox" checked={tools.includes(t)} onChange={() => toggleTool(t)} />
                  <span>{TOOL_LABELS[t]}</span>
                </label>
              ))}
            </div>
            <p className="text-[10px] text-warn mt-2">⚠ ห้ามมอบสิทธิ์ action.execute ให้ agent โดยตรง — AI เสนอ analysis เท่านั้น</p>
          </div>
          <div className="grid grid-cols-3 gap-4">
            <Input label="หน่วยประมวลผลสูงสุด" type="number" value={tokenBudget} onChange={(e) => setTokenBudget(Number(e.target.value))} />
            <Input label="เวลาทำงานสูงสุด (วินาที)" type="number" value={timeoutSec} onChange={(e) => setTimeoutSec(Number(e.target.value))} />
            <Input label="จำนวนขั้นตอนสูงสุด" type="number" value={maxSteps} onChange={(e) => setMaxSteps(Number(e.target.value))} />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <Input label="Model Version" value={modelVersion} onChange={(e) => setModelVersion(e.target.value)} />
            <Input label="Prompt Version" value={promptVersion} onChange={(e) => setPromptVersion(e.target.value)} />
          </div>
          <Select label="เปิดใช้งาน" value={String(enabled)} onChange={(e) => setEnabled(e.target.value === "true")}>
            <option value="true">เปิด</option><option value="false">ปิด</option>
          </Select>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button onClick={save}>{editing ? "บันทึก" : "สร้าง agent"}</Button>
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={!!confirmDelete} onClose={() => setConfirmDelete(null)} onConfirm={removeAgent} title="ลบผู้ช่วยวิเคราะห์" message={`ยืนยันลบ “${confirmDelete?.name || ""}”? ประวัติการวิเคราะห์เดิมจะยังคงอยู่`} confirmLabel="ลบผู้ช่วย" />
    </div>
  );
}
