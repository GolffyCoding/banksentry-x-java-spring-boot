"use client";

import { useEffect, useState } from "react";
import { Activity, Bot, Eye, FlaskConical, ShieldCheck } from "lucide-react";
import { api } from "@/lib/api";
import { Badge, Button, Card, CardHeader, EmptyState, LoadingState, PageHeader, Toast } from "@/components/ui";
import { formatDateTime, severityColor, severityLabel } from "@/lib/utils";

interface Scenario { code: string; name: string; category: string; technique: string; severity: string; description: string }
interface LabRun { id: number; scenarioCode: string; attackFamily: string; severity: string; attackerView: string; defenseOutcome: string; confidence: number | null; evidence: string[]; runAt: string }

export default function SecurityLabPage() {
  const [scenarios, setScenarios] = useState<Scenario[]>([]);
  const [runs, setRuns] = useState<LabRun[]>([]);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState<string | null>(null);
  const [latest, setLatest] = useState<LabRun | null>(null);
  const [toast, setToast] = useState<{ message: string; type: "success" | "error" } | null>(null);

  async function load() {
    setLoading(true);
    try {
      const [scenarioData, runData] = await Promise.all([
        api.get<Scenario[]>("/security-lab/scenarios"),
        api.get<LabRun[]>("/security-lab/runs?limit=30"),
      ]);
      setScenarios(scenarioData); setRuns(runData);
    } catch (error: any) {
      setToast({ message: error.message || "โหลดข้อมูล Security Lab ไม่สำเร็จ", type: "error" });
    } finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  async function simulate(scenarioCode: string) {
    setRunning(scenarioCode);
    try {
      const result = await api.post<LabRun>("/security-lab/runs", { scenarioCode });
      setLatest(result); setRuns((current) => [result, ...current].slice(0, 30));
      setToast({ message: "จำลองสถานการณ์และบันทึกผลในพื้นที่ Lab แล้ว", type: "success" });
    } catch (error: any) {
      setToast({ message: error.message || "เริ่มสถานการณ์จำลองไม่สำเร็จ", type: "error" });
    } finally { setRunning(null); }
  }

  return <div className="space-y-6">
    <PageHeader title="ห้องทดลองความปลอดภัย" subtitle="ประเมินสัญญาณสังเคราะห์ผ่านกฎใน Security Lab เพื่อดูขั้นตอนตรวจพบและควบคุม โดยไม่ส่งคำขอไปยังระบบจริง" />
    {toast && <Toast message={toast.message} type={toast.type} onClose={() => setToast(null)} />}
    <Card className="border-info/25 bg-info/5">
      <div className="flex items-start gap-3"><FlaskConical className="mt-0.5 shrink-0 text-info" size={20} /><div><h2 className="font-semibold text-slate-100">ขอบเขตการทดลอง</h2><p className="mt-1 text-sm leading-6 text-slate-500">สถานการณ์ทั้งหมดเป็นข้อมูลจำลอง เก็บใน schema <span className="font-mono">security_lab</span> แยกจาก security events และไม่เรียก API, เครือข่าย, AI provider หรือเครื่องมือของระบบ Production</p></div></div>
    </Card>

    {latest && <Card className="border-brand/25">
      <div className="mb-4 flex items-center gap-2"><Activity className="text-brand" size={18} /><h2 className="font-semibold text-slate-100">ผลการทดลองล่าสุด</h2><Badge className="tone-neutral">จำลอง</Badge></div>
      <div className="grid gap-3 lg:grid-cols-2">
        <section className="rounded-xl border border-amber-300 bg-amber-50 p-4 dark:border-amber-500/30 dark:bg-amber-500/5">
          <div className="flex items-center gap-2 text-sm font-semibold text-amber-800 dark:text-amber-200"><Eye size={16} /> มุมมอง Red Agent (จำลอง)</div>
          <p className="mt-2 text-sm leading-6 text-slate-700 dark:text-slate-300">{latest.attackerView}</p>
        </section>
        <section className="rounded-xl border border-emerald-300 bg-emerald-50 p-4 dark:border-emerald-500/30 dark:bg-emerald-500/5">
          <div className="flex items-center gap-2 text-sm font-semibold text-emerald-800 dark:text-emerald-200"><ShieldCheck size={16} /> ผลประเมินฝั่ง Blue Team (Lab)</div>
          <p className="mt-2 text-sm leading-6 text-slate-700 dark:text-slate-300">{latest.defenseOutcome}</p>
          <p className="mt-2 text-xs text-slate-500">ค่าความเชื่อมั่น: ยังไม่ได้วัด · การจำลองนี้ไม่ใช่ผล benchmark</p>
        </section>
      </div>
      <div className="mt-4"><h3 className="label">หลักฐานจำลองที่ตรวจพบ</h3><ul className="space-y-2">{latest.evidence.map((item, index) => <li key={index} className="flex gap-2 text-sm text-slate-400"><span className="text-ok">✓</span>{item}</li>)}</ul></div>
    </Card>}

    <section>
      <div className="mb-3"><h2 className="text-base font-semibold text-slate-100">สถานการณ์ทดสอบที่อนุญาต</h2><p className="mt-1 text-sm text-slate-500">เลือก fixture เพื่อเรียกกฎประเมินของ Lab โดยไม่ใช้ payload, เครือข่าย, โมเดล AI หรือปลายทางจริง</p></div>
      {loading ? <LoadingState label="กำลังโหลดสถานการณ์จำลอง" rows={4} /> : scenarios.length === 0 ? <EmptyState title="ยังไม่มีสถานการณ์" /> : <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">{scenarios.map((scenario) => <Card key={scenario.code} className="flex flex-col">
        <div className="flex items-start justify-between gap-3"><div><p className="text-xs text-slate-500">{scenario.category} · {scenario.technique}</p><h3 className="mt-1 font-semibold text-slate-100">{scenario.name}</h3></div><Badge className={severityColor(scenario.severity.toUpperCase())}>{severityLabel(scenario.severity)}</Badge></div>
        <p className="mt-3 flex-1 text-sm leading-6 text-slate-500">{scenario.description}</p>
        <Button className="mt-4 w-full" variant="secondary" disabled={!!running} onClick={() => simulate(scenario.code)}>{running === scenario.code ? "กำลังจำลอง..." : <><Bot size={15} /> จำลองสถานการณ์ใน Lab</>}</Button>
      </Card>)}</div>}
    </section>

    <Card className="p-0"><CardHeader title="ประวัติการจำลอง" subtitle={`${runs.length} รายการล่าสุด · แยกจาก production`} />{loading ? <div className="p-4"><LoadingState label="กำลังโหลดประวัติ" rows={3} /></div> : runs.length === 0 ? <EmptyState title="ยังไม่มีการจำลอง" subtitle="เริ่มทดสอบจากรายการสถานการณ์ด้านบน" /> : <div className="table-wrap"><table className="table min-w-[760px]"><thead><tr><th>เวลา</th><th>สถานการณ์</th><th>ระดับ</th><th>มุมมอง Red Agent</th><th>ผลฝั่ง Blue Team</th></tr></thead><tbody>{runs.map((run) => <tr key={run.id}><td className="whitespace-nowrap text-xs text-slate-500">{formatDateTime(run.runAt)}</td><td className="font-medium">{scenarios.find((scenario) => scenario.code === run.scenarioCode)?.name || run.scenarioCode}</td><td><Badge className={severityColor(run.severity.toUpperCase())}>{severityLabel(run.severity)}</Badge></td><td className="max-w-xs text-xs text-slate-500">{run.attackerView}</td><td className="max-w-sm text-xs text-slate-500">{run.defenseOutcome}</td></tr>)}</tbody></table></div>}</Card>
  </div>;
}
