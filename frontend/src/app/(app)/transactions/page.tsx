"use client";

import { FormEvent, useEffect, useMemo, useState } from "react";
import { api } from "@/lib/api";
import { formatBaht, formatDateTime, formatNumber, formatRelative, statusColor, statusLabel, transactionStatusLabel, severityLabel } from "@/lib/utils";
import { Badge, Button, Card, DateTimeField, EmptyState, Input, LoadingState, Modal, PageHeader, Select, Toast } from "@/components/ui";
import { ArrowDownToLine, ArrowUpRight, CalendarClock, CheckCircle2, CircleAlert, Clock3, CreditCard, Filter, Plus, Search, ShieldAlert } from "lucide-react";

interface Transaction {
  id: number; transactionId: string; sourceSystem: string; connectorId?: number;
  amount: number; currency: string; status: string; channel: string;
  fromAccount: string; toAccount: string; customerName: string; merchant: string;
  riskScore?: number; riskLevel?: string; riskConfidence?: number; riskEvidence?: string[]; eventTime: string; processed: boolean;
}
interface TransactionPage { items: Transaction[]; meta: { total: number; page: number; size: number; totalPages: number } }
interface ConnectorOption { id: number; name: string; type: string; status: string }

const SCENARIOS = [
  { value: "MIXED", label: "รายการหลากหลาย", detail: "ธุรกรรมปกติ รอตรวจ และยอดสูง" },
  { value: "HIGH_VALUE", label: "ยอดสูง", detail: "สร้างรายการยอดสูงเพื่อให้กฎตรวจจับทำงาน" },
  { value: "SUSPICIOUS", label: "น่าสงสัย", detail: "สร้างรายการที่มี IP ตรงกับข้อมูลเฝ้าระวัง" },
  { value: "FAILED", label: "ไม่สำเร็จ", detail: "สร้างรายการที่ถูกปฏิเสธหรือไม่สำเร็จ" },
];

const CHANNEL_LABELS: Record<string, string> = { mobile: "โมบายแบงก์กิ้ง", web: "อินเทอร์เน็ตแบงก์กิ้ง", qr: "QR", branch: "สาขา", atm: "ATM", api: "API", unknown: "ไม่ทราบช่องทาง" };

export default function TransactionsPage() {
  const [items, setItems] = useState<Transaction[]>([]);
  const [connectors, setConnectors] = useState<ConnectorOption[]>([]);
  const [meta, setMeta] = useState<TransactionPage["meta"]>({ total: 0, page: 0, size: 100, totalPages: 0 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [showSimulation, setShowSimulation] = useState(false);
  const [simulationBusy, setSimulationBusy] = useState(false);
  const [selected, setSelected] = useState<Transaction | null>(null);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [count, setCount] = useState(12);
  const [scenario, setScenario] = useState("MIXED");
  const [connectorId, setConnectorId] = useState("");
  const [eventTime, setEventTime] = useState("");
  const [toast, setToast] = useState<{ message: string; type: "success" | "error" } | null>(null);

  async function load(targetPage = page) {
    setLoading(true);
    const params = new URLSearchParams({ page: String(targetPage), size: "25" });
    if (status) params.set("status", status);
    if (query.trim()) params.set("query", query.trim());
    if (from) params.set("from", new Date(from).toISOString());
    if (to) params.set("to", new Date(to).toISOString());
    try {
      const result = await api.get<TransactionPage>(`/transactions?${params.toString()}`);
      setItems(result.items); setMeta(result.meta);
    } catch (error: any) {
      setToast({ message: error.message || "โหลดรายการธุรกรรมไม่สำเร็จ", type: "error" });
    } finally { setLoading(false); }
  }

  useEffect(() => { api.get<ConnectorOption[]>("/connectors").then(setConnectors).catch(() => {}); }, []);
  useEffect(() => { load(page); }, [page]);

  async function applyFilters(event: FormEvent) {
    event.preventDefault();
    if (page === 0) await load(0);
    else setPage(0);
  }

  async function simulate(event: FormEvent) {
    event.preventDefault();
    setSimulationBusy(true);
    try {
      const created = await api.post<Transaction[]>("/transactions/simulate", {
        count, scenario, connectorId: connectorId ? Number(connectorId) : null,
        eventTime: eventTime ? new Date(eventTime).toISOString() : null,
      });
      setShowSimulation(false);
      setToast({ message: `สร้างธุรกรรมตัวอย่าง ${created.length} รายการและส่งเข้าระบบตรวจจับแล้ว`, type: "success" });
      if (page === 0) await load(0);
      else setPage(0);
    } catch (error: any) {
      setToast({ message: error.message || "สร้างธุรกรรมตัวอย่างไม่สำเร็จ", type: "error" });
    } finally { setSimulationBusy(false); }
  }

  const counts = useMemo(() => ({
    completed: items.filter((item) => ["completed", "approved"].includes(item.status.toLowerCase())).length,
    review: items.filter((item) => ["review", "pending"].includes(item.status.toLowerCase())).length,
    risk: items.filter((item) => ["HIGH", "CRITICAL"].includes((item.riskLevel || "").toUpperCase())).length,
  }), [items]);

  return (
    <div className="space-y-6">
      <PageHeader title="รายการธุรกรรม" subtitle="ติดตามธุรกรรมที่รับเข้าระบบ ตรวจสอบสถานะความเสี่ยง และดูแหล่งที่มา" action={<Button onClick={() => setShowSimulation(true)}><Plus size={16} /> สร้างข้อมูลสาธิต</Button>} />
      {toast && <Toast message={toast.message} type={toast.type} onClose={() => setToast(null)} />}

      <div className="flex flex-wrap items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-950">
        <CircleAlert size={15} className="shrink-0" /> รายการที่สร้างจากปุ่มสาธิตจะถูกบันทึกเป็น event ในระบบตรวจจับและประวัติการตรวจสอบ โดยไม่ทำธุรกรรมเงินจริง
      </div>

      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-brand/10 text-brand"><CreditCard size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{formatNumber(meta.total)}</p><p className="text-xs text-slate-500">รายการตามตัวกรอง</p></div></Card>
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-emerald-500/10 text-ok"><CheckCircle2 size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{counts.completed}</p><p className="text-xs text-slate-500">สำเร็จในหน้านี้</p></div></Card>
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-amber-500/10 text-warn"><Clock3 size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{counts.review}</p><p className="text-xs text-slate-500">รอตรวจสอบในหน้านี้</p></div></Card>
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-rose-500/10 text-danger"><ShieldAlert size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{counts.risk}</p><p className="text-xs text-slate-500">ความเสี่ยงสูงในหน้านี้</p></div></Card>
      </div>

      <Card className="p-0 overflow-hidden">
        <form onSubmit={applyFilters} className="grid gap-3 border-b border-bg-border p-4 xl:grid-cols-[1.2fr_0.8fr_1fr_1fr_auto] xl:items-end">
          <label className="block"><span className="label">ค้นหาธุรกรรม</span><span className="relative block"><Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-500" /><input className="input h-11 pl-9" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="เลขที่รายการ ชื่อลูกค้า หรือบัญชี" /></span></label>
          <Select label="สถานะ" value={status} onChange={(event) => setStatus(event.target.value)}><option value="">ทุกสถานะ</option><option value="completed">สำเร็จ</option><option value="pending">รอตรวจสอบ</option><option value="review">เข้าคิวตรวจสอบ</option><option value="failed">ไม่สำเร็จ</option><option value="rejected">ปฏิเสธ</option></Select>
          <DateTimeField label="ตั้งแต่วันที่และเวลา" value={from} onChange={(event) => setFrom(event.target.value)} />
          <DateTimeField label="ถึงวันที่และเวลา" value={to} onChange={(event) => setTo(event.target.value)} />
          <Button type="submit"><Filter size={15} /> ค้นหา</Button>
        </form>

        {loading ? <div className="p-4"><LoadingState label="กำลังโหลดรายการธุรกรรม" rows={5} /></div> : items.length === 0 ? (
          <EmptyState title="ไม่พบธุรกรรม" subtitle="ปรับตัวกรอง หรือสร้างรายการสาธิตเพื่อดูการทำงานของระบบตรวจจับ" />
        ) : (
          <div className="table-wrap"><table className="table min-w-[980px]">
            <thead><tr><th>เวลา</th><th>เลขที่รายการ</th><th>ลูกค้า</th><th>บัญชีต้นทาง → ปลายทาง</th><th>จำนวนเงิน</th><th>ช่องทาง</th><th>สถานะ</th><th>ความเสี่ยง</th></tr></thead>
            <tbody>{items.map((txn) => (
              <tr key={txn.id} className="cursor-pointer" onClick={() => setSelected(txn)}>
                <td className="whitespace-nowrap text-xs text-slate-500">{formatRelative(txn.eventTime)}</td>
                <td><button type="button" onClick={(event) => { event.stopPropagation(); setSelected(txn); }} className="font-mono text-xs font-semibold text-brand-dark hover:underline">{txn.transactionId}</button></td>
                <td><div className="text-sm font-medium text-slate-200">{txn.customerName}</div><div className="text-xs text-slate-500">{txn.merchant}</div></td>
                <td className="text-xs text-slate-400">{txn.fromAccount} <ArrowUpRight size={12} className="mx-1 inline text-slate-500" /> {txn.toAccount}</td>
                <td className="whitespace-nowrap font-semibold">{formatBaht(txn.amount)}</td>
                <td className="text-xs text-slate-400">{CHANNEL_LABELS[txn.channel] || txn.channel}</td>
                <td><Badge className={statusColor(txn.status)}>{transactionStatusLabel(txn.status)}</Badge></td>
                <td>{txn.riskLevel ? txn.riskEvidence?.length && txn.riskConfidence != null ? <Badge className={statusColor(txn.riskLevel)}>{severityLabel(txn.riskLevel)} · เชื่อมั่น {Math.round(txn.riskConfidence * 100)}%</Badge> : <span className="text-xs text-warn">รอหลักฐานประกอบ</span> : <span className="text-xs text-slate-500">{txn.processed ? "ไม่พบสัญญาณเสี่ยง" : "กำลังตรวจ"}</span>}</td>
              </tr>
            ))}</tbody>
          </table></div>
        )}
        <div className="flex items-center justify-between border-t border-bg-border px-4 py-3 text-xs text-slate-500">
          <span>แสดง {items.length ? page * 25 + 1 : 0}–{page * 25 + items.length} จาก {meta.total.toLocaleString("th-TH")} รายการ</span>
          <div className="flex gap-2"><Button variant="secondary" size="sm" onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page <= 0 || loading}>ก่อนหน้า</Button><Button variant="secondary" size="sm" onClick={() => setPage((current) => current + 1)} disabled={page + 1 >= meta.totalPages || loading}>ถัดไป</Button></div>
        </div>
      </Card>

      <Modal open={showSimulation} onClose={() => setShowSimulation(false)} title="สร้างธุรกรรมตัวอย่าง" size="md">
        <form onSubmit={simulate} className="space-y-4">
          <div className="rounded-xl border border-brand/15 bg-brand/5 p-4"><div className="font-semibold text-slate-100">ข้อมูลสำหรับฝึกและสาธิต</div><p className="mt-1 text-xs leading-5 text-slate-500">ระบบจะสร้าง event ธุรกรรมและส่งให้ Rule Engine ประมวลผลเหมือนข้อมูลที่รับจาก connector โดยไม่ส่งเงินจริง</p></div>
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="จำนวนรายการ" type="number" min={1} max={100} value={count} onChange={(event) => setCount(Math.max(1, Math.min(100, Number(event.target.value))))} />
            <Select label="รูปแบบธุรกรรม" value={scenario} onChange={(event) => setScenario(event.target.value)}>{SCENARIOS.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}</Select>
          </div>
          <p className="-mt-2 text-xs text-slate-500">{SCENARIOS.find((item) => item.value === scenario)?.detail}</p>
          <Select label="แหล่งข้อมูลที่มา" value={connectorId} onChange={(event) => setConnectorId(event.target.value)}><option value="">โมบายแบงก์กิ้ง (ตัวอย่าง)</option>{connectors.filter((connector) => connector.status === "ACTIVE").map((connector) => <option key={connector.id} value={connector.id}>{connector.name}</option>)}</Select>
          <DateTimeField label="เวลาของธุรกรรม (เว้นว่างเพื่อใช้เวลาปัจจุบัน)" value={eventTime} onChange={(event) => setEventTime(event.target.value)} />
          <div className="flex flex-col-reverse gap-2 border-t border-bg-border pt-4 sm:flex-row sm:justify-end">
            <Button type="button" variant="secondary" onClick={() => setShowSimulation(false)}>ยกเลิก</Button>
            <Button type="submit" disabled={simulationBusy}>{simulationBusy ? <><span className="size-4 animate-spin rounded-full border-2 border-white/30 border-t-white" /> กำลังสร้างข้อมูล...</> : <><ArrowDownToLine size={15} /> สร้างและส่งเข้าระบบตรวจจับ</>}</Button>
          </div>
        </form>
      </Modal>

      <Modal open={!!selected} onClose={() => setSelected(null)} title={`รายละเอียดธุรกรรม ${selected?.transactionId || ""}`} size="md">
        {selected && <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-bg-soft p-4"><div><div className="text-xs text-slate-500">จำนวนเงิน</div><div className="mt-1 text-2xl font-semibold text-slate-100">{formatBaht(selected.amount)}</div></div><Badge className={statusColor(selected.status)}>{transactionStatusLabel(selected.status)}</Badge></div>
          <div className="grid gap-4 sm:grid-cols-2">
            <Detail label="ลูกค้า" value={selected.customerName} /><Detail label="ร้านค้าหรือผู้รับเงิน" value={selected.merchant} />
            <Detail label="บัญชีต้นทาง" value={selected.fromAccount} /><Detail label="บัญชีปลายทาง" value={selected.toAccount} />
            <Detail label="ช่องทาง" value={CHANNEL_LABELS[selected.channel] || selected.channel} /><Detail label="ระบบต้นทาง" value={selected.sourceSystem} />
            <Detail label="เวลารายการ" value={formatDateTime(selected.eventTime)} /><Detail label="ผลตรวจจับ" value={selected.processed ? "ตรวจสอบแล้ว" : "รอการประมวลผล"} />
            <Detail label="คะแนนคัดกรอง (ไม่ใช่ข้อสรุป)" value={selected.riskScore != null && selected.riskConfidence != null && selected.riskEvidence?.length ? `${selected.riskScore} / 100 · ความเชื่อมั่น ${Math.round(selected.riskConfidence * 100)}%` : "ยังไม่มีหลักฐานและความเชื่อมั่นประกอบครบ"} /><Detail label="ระดับความเสี่ยง" value={selected.riskLevel ? severityLabel(selected.riskLevel) : "ยังไม่มี"} />
          </div>
          <div><h3 className="label">เหตุผลจากข้อมูลที่ตรวจพบ</h3>{selected.riskEvidence?.length ? <ul className="space-y-1 rounded-lg bg-bg-soft p-3 text-sm text-slate-400">{selected.riskEvidence.map((reason, index) => <li key={index}>• {reason}</li>)}</ul> : <p className="text-sm text-slate-500">ยังไม่มีหลักฐานประกอบคะแนนนี้</p>}</div>
          <div className="rounded-lg border border-bg-border p-3 text-xs text-slate-500"><CalendarClock size={14} className="mr-2 inline" />รายการนี้ถูกบันทึกในระบบ event และส่งต่อให้ engine ตรวจจับตามรอบการทำงาน</div>
        </div>}
      </Modal>
    </div>
  );
}

function Detail({ label, value }: { label: string; value: string }) {
  return <div className="min-w-0"><div className="text-xs text-slate-500">{label}</div><div className="mt-1 break-words text-sm font-medium text-slate-200">{value}</div></div>;
}
