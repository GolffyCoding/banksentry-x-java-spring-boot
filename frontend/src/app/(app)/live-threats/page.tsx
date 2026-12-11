"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, EmptyState, Button } from "@/components/ui";
import { formatRelative, severityColor, severityLabel } from "@/lib/utils";
import { Loader2 } from "lucide-react";

interface EventDto {
  id: number; eventId: string; eventType: string; sourceSystem: string;
  eventTime: string; ingestionTime: string; riskScore: number; riskLevel: string;
  riskConfidence: number | null; riskEvidence: string[]; processed: boolean; traceId: string;
}

interface Page<T> { items: T[]; meta: { total: number; page: number; size: number; totalPages: number } }

export default function LiveThreatsPage() {
  const [items, setItems] = useState<EventDto[]>([]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(true);
  const [bursting, setBursting] = useState(false);

  async function load(p = 0) {
    setLoading(true);
    try {
      const r = await api.get<Page<EventDto>>(`/events?page=${p}&size=20`);
      setItems(r.items || []);
      setTotal(r.meta.total);
      setPage(r.meta.page);
    } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(0); const t = setInterval(() => load(page), 8000); return () => clearInterval(t); }, []);

  async function burst() {
    setBursting(true);
    try {
      await api.post("/admin/simulator/burst?count=20");
      await load(0);
    } catch {} finally { setBursting(false); }
  }

  return (
    <div>
      <PageHeader
        title="ภัยคุกคามสด"
        subtitle="สตรีมเหตุการณ์ความปลอดภัยแบบเรียลไทม์ — รีเฟรชทุก 8 วินาที"
        action={<Button onClick={burst} variant="secondary" disabled={bursting}>
          {bursting ? <Loader2 className="animate-spin" size={14} /> : null} สร้างเหตุการณ์ +20
        </Button>}
      />
      <Card className="p-0">
        {loading && items.length === 0 ? <EmptyState title="กำลังโหลด..." /> :
         items.length === 0 ? <EmptyState title="ยังไม่มีเหตุการณ์" subtitle="กดปุ่มด้านบนเพื่อสร้างเหตุการณ์สาธิต" /> :
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Event ID</th><th>ประเภท</th><th>แหล่งที่มา</th>
                  <th>ผลคัดกรองและหลักฐาน</th><th>ประมวลผลแล้ว</th><th>เวลาที่รับเหตุการณ์</th>
                </tr>
              </thead>
              <tbody>
                {items.map((e) => (
                  <tr key={e.id}>
                    <td className="font-mono text-xs text-slate-400">{e.eventId}</td>
                    <td>{e.eventType}</td>
                    <td className="text-slate-300">{e.sourceSystem || "—"}</td>
                    <td className="max-w-sm">{e.riskScore != null && e.riskConfidence != null && e.riskEvidence?.length ? <div><Badge className={severityColor(e.riskLevel)}>{severityLabel(e.riskLevel)} · ความเชื่อมั่น {Math.round(e.riskConfidence * 100)}%</Badge><p className="mt-1 text-xs text-slate-500">{e.riskEvidence[0]}</p></div> : <span className="text-xs text-slate-500">ข้อมูลหลักฐานยังไม่ครบ จึงยังสรุปผลคัดกรองไม่ได้</span>}</td>
                    <td>{e.processed ? <span className="text-ok text-xs">✓</span> : <span className="text-warn text-xs">…</span>}</td>
                    <td className="text-xs text-slate-400">{formatRelative(e.ingestionTime)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        }
        <div className="flex items-center justify-between px-4 py-3 border-t border-bg-border text-xs text-slate-400">
          <span>ทั้งหมด {total} รายการ</span>
          <div className="flex gap-2">
            <Button size="sm" variant="ghost" disabled={page === 0} onClick={() => load(page - 1)}>ก่อนหน้า</Button>
            <span className="px-3 py-1.5">หน้า {page + 1}</span>
            <Button size="sm" variant="ghost" onClick={() => load(page + 1)}>ถัดไป</Button>
          </div>
        </div>
      </Card>
    </div>
  );
}
