"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, CardHeader, PageHeader, Badge, EmptyState } from "@/components/ui";
import { formatNumber, formatRelative, severityColor, severityLabel, statusColor, statusLabel } from "@/lib/utils";
import { Activity, AlertTriangle, Zap, ShieldAlert, TrendingUp, Clock, Bot } from "lucide-react";
import {
  ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid,
  PieChart, Pie, Cell, LineChart, Line,
} from "recharts";
import Link from "next/link";

interface DashboardSummary {
  totalEvents: number; totalIncidents: number; activeIncidents: number; criticalIncidents: number;
  totalActions: number; pendingActions: number; failedActions: number; avgRiskScore: number;
  recentIncidents: Array<{ id: number; title: string; severity: string; status: string; riskScore: number; createdAt: string }>;
  eventsByLevel: Record<string, number>;
  incidentsBySeverity: Record<string, number>;
  actionsByState: Record<string, number>;
  killSwitch: boolean;
}
interface SecurityOverview {
  activeIncidents: number; criticalThreats: number; highThreats: number; highRiskTransactions: number;
  attackChains: number; blockchainRisk: number; apiThreats: number; aiAgentThreats: number;
  autonomousActions: number; activePolicies: number; approvalActions: number; rejectedActions: number;
  rollbackActions: number; executionFailures: number; honeypotRuns24h: number; pendingEvents: number;
  reviewedIncidents7d: number; falsePositiveIncidents7d: number; falsePositiveTrend: { date: string; value: number }[];
  detectionLatencyRecentP95Ms: number; detectionLatencyRecentSampleCount: number;
  detectionLatencyP95Ms: number; detectionLatencySampleCount: number;
  detectionLatency24hP95Ms: number; detectionLatency24hSampleCount: number; apiLatencyP50Ms: number;
  apiLatencyP95Ms: number; apiRequestsPerSecond: number; apiSampleCount: number; apiErrorCount: number;
  observedApiAvailabilityPercent: number; targetDetectionLatencyP95Ms: number; targetApiLatencyP95Ms: number;
  measurementWindow: string;
}

const PIE_COLORS = ["#0ea5e9", "#f59e0b", "#ef4444", "#f43f5e"];

export default function DashboardPage() {
  const [data, setData] = useState<DashboardSummary | null>(null);
  const [overview, setOverview] = useState<SecurityOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [err, setErr] = useState<string | null>(null);

  useEffect(() => {
    let mounted = true;
    async function load() {
      try {
        const [d, metrics] = await Promise.all([
          api.get<DashboardSummary>("/dashboard/summary"),
          api.get<SecurityOverview>("/dashboard/security-overview"),
        ]);
        if (mounted) { setData(d); setOverview(metrics); }
      } catch (e: any) {
        if (mounted) setErr(e.message);
      } finally {
        if (mounted) setLoading(false);
      }
    }
    load();
    const t = setInterval(load, 5000);
    return () => { mounted = false; clearInterval(t); };
  }, []);

  if (loading) return <div className="text-slate-400 text-sm">กำลังโหลดแดชบอร์ด...</div>;
  if (err) return <Card><EmptyState title="โหลดข้อมูลไม่สำเร็จ" subtitle={err} /></Card>;
  if (!data || !overview) return null;

  const stats = [
    { label: "เหตุการณ์ทั้งหมด", value: data.totalEvents, icon: Activity, color: "text-sky-400" },
    { label: "Incidents ที่เปิดอยู่", value: data.activeIncidents, icon: AlertTriangle, color: "text-amber-400" },
    { label: "ภัยคุกคามวิกฤต", value: overview.criticalThreats, icon: ShieldAlert, color: "text-rose-400" },
    { label: "ภัยคุกคามระดับสูง", value: overview.highThreats, icon: AlertTriangle, color: "text-amber-500" },
    { label: "ธุรกรรมเสี่ยงสูง", value: overview.highRiskTransactions, icon: Activity, color: "text-orange-500" },
    { label: "รออนุมัติ", value: overview.approvalActions, icon: Clock, color: "text-purple-400" },
    { label: "การตอบสนองล้มเหลว", value: overview.executionFailures, icon: TrendingUp, color: "text-red-400" },
  ];

  const eventsPie = Object.entries(data.eventsByLevel).map(([k, v]) => ({ name: k, value: v }));
  const incidentsBar = Object.entries(data.incidentsBySeverity).map(([k, v]) => ({ name: k, value: v }));
  const actionsBar = Object.entries(data.actionsByState).map(([k, v]) => ({ name: k.replace("_", " "), value: v }));

  return (
    <div>
      <PageHeader
        title="แดชบอร์ดหลัก"
        subtitle="ภาพรวมการตรวจจับ การตอบสนองอัตโนมัติ และสถานะระบบแบบเรียลไทม์ (รีเฟรชทุก 5 วินาที)"
      />

      {data.killSwitch && (
        <Card className="mb-5 border-danger/40 bg-danger/10">
          <div className="flex items-center gap-3 text-danger">
            <ShieldAlert size={20} />
            <div>
              <p className="font-semibold">Kill Switch ทำงานอยู่</p>
              <p className="text-xs text-danger/80">ระบบตอบสนองอัตโนมัติถูกหยุดชั่วคราว — event ยังถูกประมวลผลเพื่อบันทึก แต่ไม่มี action ใดถูก execute</p>
            </div>
          </div>
        </Card>
      )}

      {/* Stat cards */}
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4 mb-6">
        {stats.map((s) => {
          const Icon = s.icon;
          return (
            <Card key={s.label} className="p-4">
              <div className="flex items-center justify-between mb-2">
                <Icon className={s.color} size={18} />
              </div>
              <div className="text-2xl font-bold text-slate-100">{formatNumber(s.value)}</div>
              <div className="text-xs text-slate-400 mt-0.5">{s.label}</div>
            </Card>
          );
        })}
      </div>

      <section className="mb-6">
        <div className="mb-3"><h2 className="text-base font-semibold text-slate-100">ภาพรวมความเสี่ยงตามระบบ</h2><p className="mt-1 text-xs text-slate-500">นับจากเหตุการณ์ที่ระบบบันทึกและประเมินแล้ว ไม่ใช่ผล benchmark</p></div>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <OverviewMetric title="Attack Chain" value={overview.attackChains} detail="เหตุการณ์ที่เชื่อมโยงหลายรายการ" />
          <OverviewMetric title="Blockchain Risk" value={overview.blockchainRisk} detail="ธุรกรรม Blockchain ความเสี่ยงสูง" />
          <OverviewMetric title="API Threats" value={overview.apiThreats} detail="คำขอ API / เข้าสู่ระบบที่มีความเสี่ยง" />
          <OverviewMetric title="AI Agent Threats" value={overview.aiAgentThreats} detail="การเรียกใช้เครื่องมือ AI ความเสี่ยงสูง" />
          <OverviewMetric title="เหตุการณ์ Honeypot ใน Lab" value={overview.honeypotRuns24h} detail="การทดลองจำลอง 24 ชั่วโมง · ไม่ใช่ incident production" />
          <OverviewMetric title="เหตุการณ์รอประมวลผล" value={overview.pendingEvents} detail="ยังไม่ผ่านรอบตรวจจับล่าสุด" />
        </div>
      </section>

      <div className="grid gap-4 xl:grid-cols-3 mb-6">
        <Card className="xl:col-span-2">
          <CardHeader title="ประสิทธิภาพ Backend ที่วัดได้" subtitle="ค่าจริงตั้งแต่โปรเซสเริ่ม; เกณฑ์ด้านขวาเป็นเป้าหมายออกแบบ ไม่ใช่การรับประกัน" />
          <div className="grid gap-3 sm:grid-cols-2">
            <PerformanceMetric title="API latency p95" value={overview.apiSampleCount ? `${overview.apiLatencyP95Ms} ms` : "ยังไม่มีข้อมูล"} target={`เป้าหมาย ≤ ${overview.targetApiLatencyP95Ms} ms`} samples={`${overview.apiSampleCount} คำขอล่าสุด · p50 ${overview.apiSampleCount ? `${overview.apiLatencyP50Ms} ms` : "—"}`} />
            <PerformanceMetric title="Detection latency p95 · 30 วินาทีล่าสุด" value={overview.detectionLatencyRecentSampleCount ? `${Math.round(overview.detectionLatencyRecentP95Ms)} ms` : "ยังไม่มีข้อมูล"} target={`เป้าหมาย ≤ ${overview.targetDetectionLatencyP95Ms} ms`} samples={`${overview.detectionLatencyRecentSampleCount} เหตุการณ์ · p95 5 นาที ${overview.detectionLatencySampleCount ? `${Math.round(overview.detectionLatencyP95Ms)} ms (${overview.detectionLatencySampleCount})` : "ยังไม่มีข้อมูล"} · p95 24 ชม. ${overview.detectionLatency24hSampleCount ? `${Math.round(overview.detectionLatency24hP95Ms)} ms (${overview.detectionLatency24hSampleCount})` : "ยังไม่มีข้อมูล"}`} />
          </div>
          <p className="mt-4 text-xs text-slate-500">อัตราคำขอสำเร็จที่สังเกตได้ {overview.apiSampleCount ? `${overview.observedApiAvailabilityPercent.toFixed(2)}%` : "ยังไม่มีข้อมูล"} · {overview.apiRequestsPerSecond.toFixed(2)} คำขอ/วินาทีเฉลี่ยตั้งแต่เริ่มโปรเซส · ข้อผิดพลาด 5xx {overview.apiErrorCount} รายการ · {overview.measurementWindow}</p>
        </Card>
        <Card>
          <CardHeader title="ความแม่นยำของการแจ้งเตือน" subtitle="False Positive จากผลทบทวนของเจ้าหน้าที่ใน 7 วัน" />
          <div className="text-3xl font-semibold text-slate-100">{overview.reviewedIncidents7d ? `${Math.round(overview.falsePositiveIncidents7d / overview.reviewedIncidents7d * 100)}%` : "ยังไม่มีข้อมูล"}</div>
          <p className="mt-1 text-xs text-slate-500">{overview.falsePositiveIncidents7d} จากที่ทบทวน {overview.reviewedIncidents7d} เหตุการณ์</p>
          <div className="mt-4 flex h-20 items-end gap-1.5" aria-label="แนวโน้ม false positive 7 วัน">
            {overview.falsePositiveTrend.map((point) => <div key={point.date} className="group flex h-full flex-1 flex-col justify-end" title={`${point.date}: ${point.value} false positive`}><div className="min-h-1 rounded-t bg-brand/70" style={{ height: `${Math.max(4, Math.min(100, point.value * 20))}%` }} /><span className="mt-1 truncate text-center text-[9px] text-slate-500">{point.date.slice(5)}</span></div>)}
          </div>
          {!overview.reviewedIncidents7d && <p className="mt-2 text-xs text-warn">ต้องให้เจ้าหน้าที่ระบุผลตรวจสอบก่อน จึงคำนวณแนวโน้มได้</p>}
        </Card>
      </div>

      <Card className="mb-6">
        <CardHeader title="Autonomous Response" subtitle="นโยบายที่เปิดใช้งานและผลการตอบสนองที่บันทึกจริง" />
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
          <SmallMetric label="นโยบายที่ทำงาน" value={overview.activePolicies} />
          <SmallMetric label="ดำเนินการแล้ว" value={overview.autonomousActions} />
          <SmallMetric label="รออนุมัติ" value={overview.approvalActions} />
          <SmallMetric label="ถูกปฏิเสธ" value={overview.rejectedActions} />
          <SmallMetric label="ย้อนกลับ" value={overview.rollbackActions} />
          <SmallMetric label="ล้มเหลว" value={overview.executionFailures} />
        </div>
      </Card>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4 mb-6">
        <Card className="min-w-0 overflow-hidden">
          <CardHeader title="เหตุการณ์ตามระดับความเสี่ยง" subtitle="LOW · MEDIUM · HIGH · CRITICAL" />
          {eventsPie.every((e) => e.value === 0) ? <EmptyState title="ยังไม่มีข้อมูล" /> : (
            <ResponsiveContainer width="100%" height={220}>
              <PieChart>
                <Pie data={eventsPie} dataKey="value" nameKey="name" innerRadius={50} outerRadius={80}>
                  {eventsPie.map((_, i) => <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />)}
                </Pie>
                <Tooltip contentStyle={{ background: "var(--chart-tooltip-bg)", border: "1px solid var(--chart-tooltip-border)", color: "rgb(var(--text-primary-rgb))", borderRadius: 8 }} />
              </PieChart>
            </ResponsiveContainer>
          )}
        </Card>
        <Card className="min-w-0 overflow-hidden">
          <CardHeader title="Incidents ที่เปิดอยู่ตามความรุนแรง" />
          {incidentsBar.every((e) => e.value === 0) ? <EmptyState title="ยังไม่มี incident" /> : (
            <ResponsiveContainer width="100%" height={220}>
              <BarChart data={incidentsBar}>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
                <XAxis dataKey="name" tick={{ fill: "var(--chart-label)", fontSize: 11 }} />
                <YAxis tick={{ fill: "var(--chart-label)", fontSize: 11 }} allowDecimals={false} />
                <Tooltip contentStyle={{ background: "var(--chart-tooltip-bg)", border: "1px solid var(--chart-tooltip-border)", color: "rgb(var(--text-primary-rgb))", borderRadius: 8 }} />
                <Bar dataKey="value" fill="rgb(var(--brand-rgb))" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          )}
        </Card>
        <Card className="min-w-0 overflow-hidden">
          <CardHeader title="การกระทำอัตโนมัติตามสถานะ" />
          {actionsBar.every((e) => e.value === 0) ? <EmptyState title="ยังไม่มี action" /> : (
            <ResponsiveContainer width="100%" height={220}>
              <BarChart data={actionsBar} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" stroke="var(--chart-grid)" />
                <XAxis type="number" tick={{ fill: "var(--chart-label)", fontSize: 11 }} allowDecimals={false} />
                <YAxis type="category" dataKey="name" tick={{ fill: "var(--chart-label)", fontSize: 10 }} width={80} />
                <Tooltip contentStyle={{ background: "var(--chart-tooltip-bg)", border: "1px solid var(--chart-tooltip-border)", color: "rgb(var(--text-primary-rgb))", borderRadius: 8 }} />
                <Bar dataKey="value" fill="rgb(var(--ok-rgb))" radius={[0, 4, 4, 0]} />
              </BarChart>
            </ResponsiveContainer>
          )}
        </Card>
      </div>

      {/* Recent incidents */}
      <Card>
        <CardHeader title="Incident ล่าสุด" subtitle="5 รายการล่าสุด" action={<Link href="/incidents" className="text-xs text-brand-light hover:underline">ดูทั้งหมด →</Link>} />
        {data.recentIncidents.length === 0 ? <EmptyState title="ยังไม่มีเหตุการณ์" subtitle="ระบบกำลังตรวจสอบรายการที่เข้ามาและจะแจ้งเมื่อพบความผิดปกติ" /> : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>รหัส</th><th>หัวข้อ</th><th>ความรุนแรง</th><th>สถานะ</th><th>เวลา</th></tr>
              </thead>
              <tbody>
                {data.recentIncidents.map((i) => (
                  <tr key={i.id} className="cursor-pointer" onClick={() => window.location.href = `/incidents/${i.id}`}>
                    <td className="text-slate-400">#{i.id}</td>
                    <td>{i.title}</td>
                    <td><Badge className={severityColor(i.severity)}>{severityLabel(i.severity)}</Badge></td>
                    <td><Badge className={statusColor(i.status)}>{statusLabel(i.status)}</Badge></td>
                    <td className="text-slate-400 text-xs">{formatRelative(i.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  );
}

function OverviewMetric({ title, value, detail }: { title: string; value: number; detail: string }) {
  return <Card className="p-4"><div className="text-xs font-medium text-slate-500">{title}</div><div className="mt-1 text-2xl font-semibold text-slate-100">{formatNumber(value)}</div><p className="mt-1 text-xs leading-5 text-slate-500">{detail}</p></Card>;
}

function PerformanceMetric({ title, value, target, samples }: { title: string; value: string; target: string; samples: string }) {
  return <div className="rounded-xl border border-bg-border bg-bg-soft p-4"><p className="text-xs text-slate-500">{title}</p><p className="mt-1 text-2xl font-semibold text-slate-100">{value}</p><div className="mt-2 flex flex-wrap gap-2 text-[11px]"><span className="tone-neutral rounded-md border px-2 py-1">{target}</span><span className="text-slate-500">{samples}</span></div></div>;
}

function SmallMetric({ label, value }: { label: string; value: number }) {
  return <div className="rounded-lg bg-bg-soft px-3 py-3"><div className="text-xl font-semibold text-slate-100">{formatNumber(value)}</div><div className="mt-1 text-xs text-slate-500">{label}</div></div>;
}
