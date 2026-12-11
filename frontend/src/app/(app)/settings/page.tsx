"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Button, Input, Select, EmptyState, Toast } from "@/components/ui";
import { formatRelative } from "@/lib/utils";
import { Save } from "lucide-react";

interface Setting { id: number; category: string; key: string; value: string; updatedAt: string }

const CATEGORIES = ["detection", "response", "simulator", "notification"];
const DESCRIPTIONS: Record<string, string> = {
  "detection.highRiskThreshold": "คะแนนเสี่ยงที่ถือว่าสูง (0-100)",
  "detection.criticalRiskThreshold": "คะแนนเสี่ยงที่ถือว่าวิกฤต (0-100)",
  "detection.autoCreateIncidentThreshold": "คะแนนเสี่ยงที่ Rule Engine จะสร้าง incident อัตโนมัติ (0-100)",
  "response.autoExecuteL2": "อนุญาตให้ L2 (revoke session) execute อัตโนมัติ (true/false)",
  "response.autoExecuteL3": "อนุญาตให้ L3 (disable API key) execute อัตโนมัติ (true/false)",
  "response.l4RequiresApproval": "L4 ต้องมี Human Approval เสมอ (บังคับ)",
  "simulator.defaultSeverity": "ระดับความรุนแรงเริ่มต้นของ event ที่ simulator สร้าง",
};

export default function SettingsPage() {
  const [items, setItems] = useState<Setting[]>([]);
  const [loading, setLoading] = useState(true);
  const [edited, setEdited] = useState<Record<string, string>>({});
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);
  const [showAdd, setShowAdd] = useState(false);
  const [newCat, setNewCat] = useState("detection"); const [newKey, setNewKey] = useState(""); const [newValue, setNewValue] = useState("");

  async function load() {
    setLoading(true);
    try { setItems(await api.get<Setting[]>("/settings")); } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  async function saveOne(s: Setting) {
    const value = edited[s.id] ?? s.value;
    try {
      await api.post("/settings", { category: s.category, key: s.key, value });
      setToast({ msg: `บันทึก ${s.category}.${s.key} = ${value} — มีผลทันที`, type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }
  async function addNew() {
    if (!newKey) return;
    try {
      await api.post("/settings", { category: newCat, key: newKey, value: newValue });
      setToast({ msg: "เพิ่ม setting แล้ว", type: "success" });
      setShowAdd(false); setNewKey(""); setNewValue("");
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  const grouped = items.reduce<Record<string, Setting[]>>((acc, s) => {
    (acc[s.category] = acc[s.category] || []).push(s);
    return acc;
  }, {});

  return (
    <div>
      <PageHeader
        title="ตั้งค่าระบบ (System Settings)"
        subtitle="การตั้งค่ารันไทม์ของ Rule Engine / Response Engine / Simulator — แอดมินแก้ไขได้จาก UI มีผลทันที ไม่ต้องแก้โค้ด"
        action={<Button onClick={() => setShowAdd(true)}>เพิ่ม setting</Button>}
      />
      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      {loading ? <Card><EmptyState title="กำลังโหลด..." /></Card> : Object.entries(grouped).map(([cat, list]) => (
        <Card key={cat} className="mb-4">
          <h3 className="text-sm font-semibold text-slate-100 mb-3 uppercase tracking-wide">{cat}</h3>
          <div className="space-y-3">
            {list.map((s) => (
              <div key={s.id} className="grid grid-cols-12 gap-3 items-center">
                <div className="col-span-3">
                  <div className="text-xs font-mono text-slate-200">{s.key}</div>
                  <div className="text-[10px] text-slate-500">{DESCRIPTIONS[`${s.category}.${s.key}`] || ""}</div>
                </div>
                <input
                  className="input col-span-7"
                  value={edited[s.id] ?? s.value}
                  onChange={(e) => setEdited({ ...edited, [s.id]: e.target.value })}
                />
                <Button size="sm" variant="secondary" className="col-span-1" onClick={() => saveOne(s)}><Save size={12} /></Button>
                <span className="col-span-1 text-[10px] text-slate-500">{formatRelative(s.updatedAt)}</span>
              </div>
            ))}
          </div>
        </Card>
      ))}

      {showAdd && (
        <Card className="mb-4 border-brand/40">
          <h3 className="text-sm font-semibold text-slate-100 mb-3">เพิ่ม setting ใหม่</h3>
          <div className="grid grid-cols-12 gap-3 items-end">
            <Select className="col-span-3" label="Category" value={newCat} onChange={(e) => setNewCat(e.target.value)}>
              {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
            </Select>
            <Input className="col-span-4" label="Key" value={newKey} onChange={(e) => setNewKey(e.target.value)} placeholder="myKey" />
            <Input className="col-span-4" label="Value" value={newValue} onChange={(e) => setNewValue(e.target.value)} placeholder="true / 70 / string" />
            <Button className="col-span-1" onClick={addNew}>เพิ่ม</Button>
          </div>
        </Card>
      )}
    </div>
  );
}
