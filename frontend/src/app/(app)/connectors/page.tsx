"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import {
  Badge, Button, Card, ConfirmDialog, EmptyState, Input, LoadingState, Modal,
  PageHeader, Select, Toast,
} from "@/components/ui";
import { connectorTypeLabel, formatBaht, formatDateTime, formatRelative, statusColor, statusLabel, transactionStatusLabel } from "@/lib/utils";
import { Activity, CheckCircle2, Cloud, CreditCard, FlaskConical, Landmark, Loader2, Network, Pencil, Plus, Power, Server, Trash2, XCircle } from "lucide-react";

interface Connector {
  id: number; name: string; type: string; status: string;
  config: Record<string, any>; createdAt: string; updatedAt: string;
  lastTestStatus?: string; lastTestMessage?: string; lastTestAt?: string;
  lastTestLatencyMs?: number; lastRecordsReceived?: number;
}
interface TransactionSample {
  id: number; transactionId: string; amount: number; currency: string; status: string;
  channel: string; customerName: string; merchant: string; riskLevel?: string; eventTime: string;
}
interface TestResult {
  connectorId: number; connectorName: string; status: string; mode: string; checkedAt: string;
  latencyMs: number; recordsReceived: number; eventsCreated: number; message: string;
  steps: { name: string; status: string; detail: string; durationMs: number }[];
  transactions: TransactionSample[];
}

const TYPES = ["BANKING", "PAYMENT", "BLOCKCHAIN", "API", "CLOUD", "NETWORK", "IAM", "AI"];
const ICONS: Record<string, any> = { BANKING: Landmark, PAYMENT: CreditCard, BLOCKCHAIN: Network, API: Server, CLOUD: Cloud, NETWORK: Activity, IAM: ShieldIcon, AI: Activity };

function ShieldIcon({ size = 18 }: { size?: number }) { return <CheckCircle2 size={size} />; }

export default function ConnectorsPage() {
  const [items, setItems] = useState<Connector[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [testingId, setTestingId] = useState<number | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<Connector | null>(null);
  const [testResult, setTestResult] = useState<TestResult | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<Connector | null>(null);
  const [toast, setToast] = useState<{ message: string; type: "success" | "error" } | null>(null);
  const [name, setName] = useState("");
  const [type, setType] = useState("BANKING");
  const [status, setStatus] = useState("ACTIVE");
  const [connectionMode, setConnectionMode] = useState("DEMO");
  const [endpoint, setEndpoint] = useState("");
  const [sourceCode, setSourceCode] = useState("");
  const [syncInterval, setSyncInterval] = useState(5);

  async function load(showLoading = true) {
    if (showLoading) setLoading(true);
    try { setItems(await api.get<Connector[]>("/connectors")); }
    catch (error: any) { setToast({ message: error.message || "โหลดรายการตัวเชื่อมต่อไม่สำเร็จ", type: "error" }); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  function openCreate() {
    setEditing(null); setName(""); setType("BANKING"); setStatus("ACTIVE"); setConnectionMode("DEMO");
    setEndpoint(""); setSourceCode(""); setSyncInterval(5); setShowForm(true);
  }
  function openEdit(connector: Connector) {
    const config = connector.config || {};
    setEditing(connector); setName(connector.name); setType(connector.type); setStatus(connector.status);
    setConnectionMode(config.connectionMode || "DEMO");
    setEndpoint(config.healthCheckUrl || config.endpoint || config.rpc || config.url || "");
    setSourceCode(config.sourceCode || ""); setSyncInterval(Number(config.syncIntervalMinutes || 5));
    setShowForm(true);
  }

  async function save(event: React.FormEvent) {
    event.preventDefault();
    if (connectionMode === "LIVE_HTTP" && !endpoint.toLowerCase().startsWith("https://")) {
      setToast({ message: "การตรวจปลายทางจริงต้องใช้ URL ที่ขึ้นต้นด้วย https://", type: "error" });
      return;
    }
    setSaving(true);
    const body = {
      name, type, status,
      config: {
        connectionMode,
        endpoint,
        healthCheckUrl: endpoint,
        sourceCode,
        syncIntervalMinutes: syncInterval,
      },
    };
    try {
      if (editing) await api.put(`/connectors/${editing.id}`, body);
      else await api.post("/connectors", body);
      setShowForm(false);
      setToast({ message: editing ? "บันทึกการเปลี่ยนแปลงแล้ว" : "เพิ่มตัวเชื่อมต่อแล้ว", type: "success" });
      await load(false);
    } catch (error: any) {
      setToast({ message: error.message || "บันทึกตัวเชื่อมต่อไม่สำเร็จ", type: "error" });
    } finally { setSaving(false); }
  }

  async function test(connector: Connector) {
    setTestingId(connector.id);
    try {
      const result = await api.post<TestResult>(`/connectors/${connector.id}/test`);
      setTestResult(result);
      setToast({ message: result.status === "SUCCESS" ? "ตรวจสอบตัวเชื่อมต่อเรียบร้อย" : "ตรวจสอบไม่ผ่าน โปรดดูรายละเอียด", type: result.status === "SUCCESS" ? "success" : "error" });
      await load(false);
    } catch (error: any) {
      setToast({ message: error.message || "ทดสอบการเชื่อมต่อไม่สำเร็จ", type: "error" });
    } finally { setTestingId(null); }
  }

  async function toggle(connector: Connector) {
    try {
      await api.post(`/connectors/${connector.id}/toggle`, { enabled: connector.status !== "ACTIVE" });
      setToast({ message: connector.status === "ACTIVE" ? "ปิดตัวเชื่อมต่อแล้ว" : "เปิดตัวเชื่อมต่อแล้ว", type: "success" });
      await load(false);
    } catch (error: any) { setToast({ message: error.message || "เปลี่ยนสถานะไม่สำเร็จ", type: "error" }); }
  }

  async function remove() {
    if (!confirmDelete) return;
    try {
      await api.del(`/connectors/${confirmDelete.id}`);
      setToast({ message: "ลบตัวเชื่อมต่อแล้ว", type: "success" });
      setConfirmDelete(null);
      await load(false);
    } catch (error: any) { setToast({ message: error.message || "ลบตัวเชื่อมต่อไม่สำเร็จ", type: "error" }); }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="ตัวเชื่อมต่อระบบ"
        subtitle="กำหนดแหล่งข้อมูล ทดสอบสถานะ และติดตามข้อมูลที่เข้าสู่ระบบตรวจจับ"
        action={<Button onClick={openCreate}><Plus size={16} /> เพิ่มแหล่งข้อมูล</Button>}
      />
      {toast && <Toast message={toast.message} type={toast.type} onClose={() => setToast(null)} />}

      <div className="grid gap-3 sm:grid-cols-3">
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-brand/10 text-brand"><Server size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{items.length}</p><p className="text-xs text-slate-500">แหล่งข้อมูลที่ลงทะเบียน</p></div></Card>
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-emerald-500/10 text-ok"><CheckCircle2 size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{items.filter((item) => item.status === "ACTIVE").length}</p><p className="text-xs text-slate-500">เปิดใช้งาน</p></div></Card>
        <Card className="flex items-center gap-3"><div className="grid size-10 place-items-center rounded-xl bg-sky-500/10 text-info"><Activity size={19} /></div><div><p className="text-xl font-semibold text-slate-100">{items.filter((item) => item.lastTestStatus === "SUCCESS").length}</p><p className="text-xs text-slate-500">ทดสอบผ่านล่าสุด</p></div></Card>
      </div>

      <div className="rounded-xl border border-sky-200 bg-sky-50 p-4 text-sm leading-6 text-sky-950">
        <div className="font-semibold">การทดสอบมี 2 รูปแบบ</div>
        <div className="mt-1 text-xs text-sky-900/80">โหมดจำลองจะสร้างธุรกรรมตัวอย่างและส่งเข้า Rule Engine จริง ส่วนโหมดปลายทางจริงจะตรวจ HTTPS health endpoint ที่กำหนด โดยยังไม่ดึงรายการธุรกรรมหรือส่งข้อมูลรับรอง</div>
      </div>

      {loading ? <LoadingState label="กำลังโหลดแหล่งข้อมูล" rows={4} /> : items.length === 0 ? (
        <Card><EmptyState title="ยังไม่มีแหล่งข้อมูล" subtitle="เพิ่มระบบธนาคารหรือช่องทางชำระเงินเพื่อเริ่มติดตามข้อมูล" /></Card>
      ) : (
        <div className="grid gap-4 xl:grid-cols-2">
          {items.map((connector) => {
            const Icon = ICONS[connector.type] || Server;
            const config = connector.config || {};
            const endpointValue = config.healthCheckUrl || config.endpoint || config.rpc || config.url || "ยังไม่ได้กำหนดปลายทาง";
            return (
              <Card key={connector.id} className="p-0 overflow-hidden">
                <div className="flex items-start justify-between gap-3 border-b border-bg-border p-5">
                  <div className="flex min-w-0 items-center gap-3">
                    <div className="grid size-11 shrink-0 place-items-center rounded-xl bg-brand/10 text-brand"><Icon size={20} /></div>
                    <div className="min-w-0"><h2 className="truncate font-semibold text-slate-100">{connector.name}</h2><p className="mt-1 text-xs text-slate-500">{connectorTypeLabel(connector.type)} · {config.connectionMode === "LIVE_HTTP" ? "ตรวจปลายทางจริง" : "โหมดจำลองข้อมูล"}</p></div>
                  </div>
                  <Badge className={statusColor(connector.status)}>{statusLabel(connector.status)}</Badge>
                </div>
                <div className="grid gap-x-5 gap-y-4 p-5 sm:grid-cols-2">
                  <div className="min-w-0"><div className="text-xs text-slate-500">ปลายทาง</div><div className="mt-1 truncate font-mono text-xs text-slate-300" title={endpointValue}>{endpointValue}</div></div>
                  <div><div className="text-xs text-slate-500">รอบรับข้อมูล</div><div className="mt-1 text-sm font-medium text-slate-200">ทุก {config.syncIntervalMinutes || 5} นาที</div></div>
                  <div className="sm:col-span-2 rounded-lg bg-bg-soft/70 p-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2 text-xs font-medium text-slate-400"><Activity size={14} /> ผลทดสอบล่าสุด</div>
                      {connector.lastTestStatus ? <Badge className={statusColor(connector.lastTestStatus)}>{statusLabel(connector.lastTestStatus)}</Badge> : <span className="text-xs text-slate-500">ยังไม่เคยทดสอบ</span>}
                    </div>
                    {connector.lastTestAt && <div className="mt-2 text-xs text-slate-500">{formatDateTime(connector.lastTestAt)} · {connector.lastTestLatencyMs || 0} ms · รับข้อมูล {connector.lastRecordsReceived || 0} รายการ</div>}
                    {connector.lastTestMessage && <p className="mt-1 text-xs leading-5 text-slate-400">{connector.lastTestMessage}</p>}
                  </div>
                </div>
                <div className="flex flex-wrap items-center gap-2 border-t border-bg-border bg-bg-soft/40 px-5 py-3">
                  <Button size="sm" onClick={() => test(connector)} disabled={testingId !== null}>
                    {testingId === connector.id ? <><Loader2 className="animate-spin" size={14} /> กำลังตรวจ...</> : <><FlaskConical size={14} /> ทดสอบการเชื่อมต่อ</>}
                  </Button>
                  <Button size="sm" variant="secondary" onClick={() => toggle(connector)} disabled={testingId === connector.id}><Power size={14} /> {connector.status === "ACTIVE" ? "ปิดใช้งาน" : "เปิดใช้งาน"}</Button>
                  <Button size="sm" variant="ghost" onClick={() => openEdit(connector)}><Pencil size={14} /> แก้ไข</Button>
                  <button type="button" onClick={() => setConfirmDelete(connector)} className="ml-auto rounded-lg p-2 text-slate-500 hover:bg-danger/10 hover:text-danger" aria-label={`ลบ ${connector.name}`}><Trash2 size={15} /></button>
                </div>
              </Card>
            );
          })}
        </div>
      )}

      <Modal open={showForm} onClose={() => setShowForm(false)} title={editing ? "แก้ไขแหล่งข้อมูล" : "เพิ่มแหล่งข้อมูล"} size="md">
        <form onSubmit={save} className="space-y-4">
          <Input label="ชื่อแหล่งข้อมูล" value={name} onChange={(event) => setName(event.target.value)} required placeholder="เช่น ระบบธนาคารหลัก" />
          <div className="grid gap-4 sm:grid-cols-2">
            <Select label="ประเภทระบบ" value={type} onChange={(event) => setType(event.target.value)}>{TYPES.map((item) => <option key={item} value={item}>{connectorTypeLabel(item)}</option>)}</Select>
            <Select label="สถานะการใช้งาน" value={status} onChange={(event) => setStatus(event.target.value)}><option value="ACTIVE">เปิดใช้งาน</option><option value="INACTIVE">ปิดใช้งาน</option></Select>
          </div>
          <Select label="รูปแบบการทดสอบ" value={connectionMode} onChange={(event) => setConnectionMode(event.target.value)}>
            <option value="DEMO">จำลองรับข้อมูลและส่งเข้าระบบตรวจจับ</option>
            <option value="LIVE_HTTP">ตรวจ HTTPS health endpoint จริง</option>
          </Select>
          <Input label={connectionMode === "LIVE_HTTP" ? "HTTPS health endpoint" : "ปลายทางอ้างอิง"} type="url" value={endpoint} onChange={(event) => setEndpoint(event.target.value)} required placeholder="https://ระบบขององค์กร/health" />
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="รหัสแหล่งข้อมูล (ถ้ามี)" value={sourceCode} onChange={(event) => setSourceCode(event.target.value)} placeholder="เช่น CORE-BANK-01" />
            <Input label="รอบรับข้อมูล (นาที)" type="number" min={1} max={1440} value={syncInterval} onChange={(event) => setSyncInterval(Number(event.target.value))} />
          </div>
          <div className="rounded-lg border border-bg-border bg-bg-soft/60 p-3 text-xs leading-5 text-slate-500">
            {connectionMode === "LIVE_HTTP"
              ? "ระบบจะส่งคำขอ HTTPS แบบ GET ไปยังปลายทางเมื่อกดทดสอบ ใช้เฉพาะ health endpoint ที่องค์กรอนุมัติและไม่ต้องมีข้อมูลรับรองใน URL"
              : "เมื่อกดทดสอบ ระบบจะสร้างธุรกรรมสาธิต 3 รายการ แล้วส่งเข้า event store และ Rule Engine ของระบบนี้"}
          </div>
          <div className="flex flex-col-reverse gap-2 border-t border-bg-border pt-4 sm:flex-row sm:justify-end">
            <Button variant="secondary" type="button" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button type="submit" disabled={saving}>{saving ? <><Loader2 className="animate-spin" size={15} /> กำลังบันทึก...</> : <><CheckCircle2 size={15} /> {editing ? "บันทึกการเปลี่ยนแปลง" : "เพิ่มแหล่งข้อมูล"}</>}</Button>
          </div>
        </form>
      </Modal>

      <Modal open={!!testResult} onClose={() => setTestResult(null)} title={`ผลการตรวจ: ${testResult?.connectorName || "ตัวเชื่อมต่อ"}`} size="lg">
        {testResult && <div className="space-y-5">
          <div className={`rounded-xl border p-4 ${testResult.status === "SUCCESS" ? "border-emerald-300 bg-emerald-50 text-emerald-950" : "border-rose-300 bg-rose-50 text-rose-950"}`}>
            <div className="flex items-start gap-3">
              {testResult.status === "SUCCESS" ? <CheckCircle2 className="mt-0.5 shrink-0 text-emerald-700" /> : <XCircle className="mt-0.5 shrink-0 text-rose-700" />}
              <div className="flex-1"><div className="font-semibold">{testResult.status === "SUCCESS" ? "ตรวจสอบสำเร็จ" : "ตรวจสอบไม่สำเร็จ"}</div><p className="mt-1 text-sm leading-6">{testResult.message}</p></div>
            </div>
            <div className="mt-3 flex flex-wrap gap-x-5 gap-y-1 text-xs opacity-80"><span>รูปแบบ: {testResult.mode === "LIVE_HTTP" ? "ปลายทางจริง" : "จำลองในระบบ"}</span><span>ใช้เวลา: {testResult.latencyMs} ms</span><span>รายการที่รับ: {testResult.recordsReceived}</span><span>Event ที่สร้าง: {testResult.eventsCreated}</span><span>{formatDateTime(testResult.checkedAt)}</span></div>
          </div>

          <section><h3 className="mb-3 text-sm font-semibold text-slate-100">ขั้นตอนการทำงาน</h3><ol className="space-y-2">
            {testResult.steps.map((step, index) => <li key={`${step.name}-${index}`} className="flex items-start gap-3 rounded-lg border border-bg-border bg-bg-card p-3">
              <span className={`grid size-7 shrink-0 place-items-center rounded-full text-xs font-semibold ${step.status === "SUCCESS" ? "bg-emerald-500/10 text-ok" : step.status === "FAILED" ? "bg-danger/10 text-danger" : "bg-bg-soft text-slate-500"}`}>{step.status === "SUCCESS" ? <CheckCircle2 size={15} /> : step.status === "FAILED" ? <XCircle size={15} /> : index + 1}</span>
              <div className="min-w-0 flex-1"><div className="flex flex-wrap items-center justify-between gap-2"><span className="text-sm font-medium text-slate-200">{step.name}</span><Badge className={statusColor(step.status)}>{statusLabel(step.status)}</Badge></div><p className="mt-1 text-xs leading-5 text-slate-500">{step.detail}</p></div>
            </li>)}
          </ol></section>

          {testResult.transactions.length > 0 && <section><h3 className="mb-3 text-sm font-semibold text-slate-100">ธุรกรรมที่เข้าระบบจากการทดสอบ</h3><div className="overflow-x-auto rounded-xl border border-bg-border"><table className="table min-w-[650px]"><thead><tr><th>เลขที่รายการ</th><th>ลูกค้า / ร้านค้า</th><th>จำนวนเงิน</th><th>สถานะ</th><th>เวลา</th></tr></thead><tbody>{testResult.transactions.map((txn) => <tr key={txn.id}><td className="font-mono text-xs text-slate-300">{txn.transactionId}</td><td><div className="text-sm">{txn.customerName}</div><div className="text-xs text-slate-500">{txn.merchant}</div></td><td className="font-medium">{formatBaht(txn.amount)}</td><td><Badge className={statusColor(txn.status)}>{transactionStatusLabel(txn.status)}</Badge></td><td className="text-xs text-slate-500">{formatRelative(txn.eventTime)}</td></tr>)}</tbody></table></div></section>}
        </div>}
      </Modal>

      <ConfirmDialog open={!!confirmDelete} onClose={() => setConfirmDelete(null)} onConfirm={remove} title="ลบแหล่งข้อมูล" message={`ยืนยันลบ “${confirmDelete?.name || ""}”? เหตุการณ์เก่าจะยังคงเก็บไว้ในประวัติ`} confirmLabel="ลบแหล่งข้อมูล" />
    </div>
  );
}
