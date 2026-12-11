"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, Button, Input, Select, EmptyState, Modal, Toast, ConfirmDialog } from "@/components/ui";
import { formatRelative } from "@/lib/utils";
import { Plus, Trash2, Network } from "lucide-react";

interface TI {
  id: number; indicatorType: string; indicatorValue: string; reputation: string;
  source: string; confidence: number; firstSeen: string; lastSeen: string;
  expiresAt: string | null; license: string;
}

const TYPES = ["IP", "DOMAIN", "URL", "FILE_HASH", "WALLET", "CVE", "MALWARE"];
const REPUTATIONS = ["CLEAN", "SUSPICIOUS", "MALICIOUS"];

function repColor(r: string): string {
  switch ((r || "").toUpperCase()) {
    case "MALICIOUS": return "tone-critical";
    case "SUSPICIOUS": return "tone-medium";
    case "CLEAN": return "tone-good";
    default: return "tone-neutral";
  }
}
const TYPE_LABELS: Record<string, string> = { IP:"ที่อยู่ IP", DOMAIN:"ชื่อโดเมน", URL:"ลิงก์เว็บไซต์", FILE_HASH:"รหัสไฟล์", WALLET:"กระเป๋าสินทรัพย์ดิจิทัล", CVE:"ช่องโหว่ระบบ", MALWARE:"มัลแวร์" };
const REP_LABELS: Record<string, string> = { CLEAN:"ปกติ", SUSPICIOUS:"น่าสงสัย", MALICIOUS:"อันตราย" };

export default function ThreatIntelPage() {
  const [items, setItems] = useState<TI[]>([]);
  const [loading, setLoading] = useState(true);
  const [confirmDelete, setConfirmDelete] = useState<TI | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);
  const [type, setType] = useState("IP"); const [value, setValue] = useState("");
  const [reputation, setReputation] = useState("MALICIOUS"); const [source, setSource] = useState("เจ้าหน้าที่");
  const [confidence, setConfidence] = useState(0.9);

  async function load() {
    setLoading(true);
    try { setItems(await api.get<TI[]>("/threat-intel")); } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  async function save() {
    const body = { indicatorType: type, indicatorValue: value, reputation, source, confidence, expiresAt: null, license: "demo" };
    try {
      await api.post("/threat-intel", body);
      setShowForm(false); setValue("");
      setToast({ msg: "เพิ่มข้อมูลเฝ้าระวังแล้ว ระบบจะนำไปใช้ประกอบการตรวจเหตุการณ์", type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }
  async function del(item: TI) {
    setConfirmDelete(item);
  }
  async function removeIndicator() {
    if (!confirmDelete) return;
    try { await api.del(`/threat-intel/${confirmDelete.id}`); setToast({ msg: "ลบข้อมูลเฝ้าระวังแล้ว", type: "success" }); setConfirmDelete(null); load(); } catch (e: any) { setToast({ msg: e.message, type: "error" }); }
  }

  return (
    <div>
      <PageHeader
        title="ข้อมูลเฝ้าระวังภัยคุกคาม"
        subtitle="รายการ IP เว็บไซต์ ไฟล์ และช่องโหว่ที่ใช้ประกอบการตรวจสอบเหตุการณ์"
        action={<Button onClick={() => setShowForm(true)}><Plus size={14} /> เพิ่มรายการเฝ้าระวัง</Button>}
      />
      {toast && <Toast message={toast.msg} type={toast.type === "success" ? "success" : "error"} onClose={() => setToast(null)} />}

      <Card className="p-0">
        {loading ? <EmptyState title="กำลังโหลด..." /> : items.length === 0 ? <EmptyState title="ยังไม่มี indicator" /> :
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>ประเภท</th><th>ข้อมูลที่เฝ้าระวัง</th><th>ผลประเมิน</th><th>แหล่งที่มา</th><th>ความเชื่อมั่น</th><th>พบล่าสุด</th><th>การจัดการ</th></tr></thead>
              <tbody>
                {items.map((t) => (
                  <tr key={t.id}>
                    <td><Badge className="bg-bg-soft text-slate-300 border-bg-border">{TYPE_LABELS[t.indicatorType] || t.indicatorType}</Badge></td>
                    <td className="font-mono text-xs text-slate-200">{t.indicatorValue}</td>
                    <td><Badge className={repColor(t.reputation)}>{REP_LABELS[t.reputation] || t.reputation}</Badge></td>
                    <td className="text-xs text-slate-400">{t.source}</td>
                    <td>{(t.confidence * 100).toFixed(0)}%</td>
                    <td className="text-xs text-slate-400">{formatRelative(t.lastSeen)}</td>
                    <td><button type="button" aria-label={`ลบ ${t.indicatorValue}`} title="ลบข้อมูลเฝ้าระวัง" onClick={() => del(t)} className="cursor-pointer text-danger hover:scale-110"><Trash2 size={15} /></button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
      </Card>

      <Modal open={showForm} onClose={() => setShowForm(false)} title="เพิ่มข้อมูลเฝ้าระวัง">
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <Select label="ประเภท" value={type} onChange={(e) => setType(e.target.value)}>
              {TYPES.map((t) => <option key={t} value={t}>{TYPE_LABELS[t]}</option>)}
            </Select>
            <Select label="ผลประเมินเบื้องต้น" value={reputation} onChange={(e) => setReputation(e.target.value)}>
              {REPUTATIONS.map((r) => <option key={r} value={r}>{REP_LABELS[r]}</option>)}
            </Select>
          </div>
          <Input label="ค่าที่ต้องการเฝ้าระวัง" value={value} onChange={(e) => setValue(e.target.value)} placeholder="เช่น IP address, ลิงก์, หรือรหัสไฟล์" required />
          <div className="grid grid-cols-2 gap-4">
            <Input label="แหล่งที่มา" value={source} onChange={(e) => setSource(e.target.value)} />
            <Input label="ระดับความเชื่อมั่น (0–1)" type="number" min="0" max="1" step="0.01" value={confidence} onChange={(e) => setConfidence(Number(e.target.value))} />
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button onClick={save}>เพิ่ม</Button>
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={!!confirmDelete} onClose={() => setConfirmDelete(null)} onConfirm={removeIndicator} title="ลบข้อมูลเฝ้าระวัง" message={`ยืนยันลบ ${confirmDelete?.indicatorValue || "ข้อมูลนี้"} ออกจากรายการที่ระบบใช้ตรวจเหตุการณ์?`} confirmLabel="ลบข้อมูล" />
    </div>
  );
}
