"use client";

import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import { Card, PageHeader, Badge, EmptyState, Button, Select } from "@/components/ui";
import { formatRelative, severityColor, severityLabel, statusColor, statusLabel } from "@/lib/utils";

interface IncidentDto {
  id: number; title: string; severity: string; status: string;
  summary: string; createdAt: string; verdict: string;
}
interface Page<T> { items: T[]; meta: { total: number; page: number; size: number; totalPages: number } }

export default function IncidentsPage() {
  const [items, setItems] = useState<IncidentDto[]>([]);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [statusFilter, setStatusFilter] = useState("");
  const [loading, setLoading] = useState(true);

  async function load(p = 0, status = statusFilter) {
    setLoading(true);
    try {
      const qs = new URLSearchParams({ page: String(p), size: "20" });
      if (status) qs.set("status", status);
      const r = await api.get<Page<IncidentDto>>(`/incidents?${qs}`);
      setItems(r.items || []);
      setTotal(r.meta.total);
      setPage(r.meta.page);
    } catch {} finally { setLoading(false); }
  }
  useEffect(() => { load(0); }, []);
  useEffect(() => { const t = setInterval(() => load(page), 10000); return () => clearInterval(t); }, [page]);

  return (
    <div>
      <PageHeader
        title="เหตุการณ์ที่ต้องตรวจสอบ"
        subtitle="รายการแจ้งเตือนจากระบบตรวจจับและงานตรวจสอบที่เจ้าหน้าที่กำลังดำเนินการ"
        action={<Select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value); load(0, e.target.value); }}>
          <option value="">ทุกสถานะ</option>
          <option value="OPEN">เปิดใหม่</option>
          <option value="INVESTIGATING">กำลังตรวจสอบ</option>
          <option value="CONTAINED">ควบคุมแล้ว</option>
          <option value="RESOLVED">แก้ไขแล้ว</option>
          <option value="CLOSED">ปิดเหตุการณ์</option>
        </Select>}
      />
      <Card className="p-0">
        {loading && items.length === 0 ? <EmptyState title="กำลังโหลด..." /> :
         items.length === 0 ? <EmptyState title="ยังไม่มีเหตุการณ์" subtitle="ระบบจะแจ้งรายการที่ต้องตรวจสอบเมื่อพบความผิดปกติ" /> :
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>รหัส</th><th>หัวข้อเหตุการณ์</th><th>ความรุนแรง</th><th>สถานะ</th><th>ผลทบทวน</th><th>สรุปและเหตุผล</th><th>เวลา</th></tr>
              </thead>
              <tbody>
                {items.map((i) => (
                  <tr key={i.id} className="cursor-pointer" onClick={() => window.location.href = `/incidents/${i.id}`}>
                    <td className="text-slate-400">#{i.id}</td>
                    <td className="font-medium text-slate-100">{i.title}</td>
                    <td><Badge className={severityColor(i.severity)}>{severityLabel(i.severity)}</Badge></td>
                    <td><Badge className={statusColor(i.status)}>{statusLabel(i.status)}</Badge></td>
                    <td><Badge className={i.verdict === "FALSE_POSITIVE" ? "tone-medium" : i.verdict === "CONFIRMED_THREAT" ? "tone-critical" : "tone-neutral"}>{i.verdict === "FALSE_POSITIVE" ? "ผลบวกลวง" : i.verdict === "CONFIRMED_THREAT" ? "ยืนยันภัยคุกคาม" : "ยังไม่ทบทวน"}</Badge></td>
                    <td className="text-xs text-slate-400 max-w-md truncate">{i.summary || "—"}</td>
                    <td className="text-xs text-slate-400">{formatRelative(i.createdAt)}</td>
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
