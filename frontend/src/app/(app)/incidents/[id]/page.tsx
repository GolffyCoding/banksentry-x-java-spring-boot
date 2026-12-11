"use client";

import { useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { Card, CardHeader, PageHeader, Badge, Button, Select, Input, Textarea, EmptyState, Modal, Toast, LoadingState } from "@/components/ui";
import { eventTypeLabel, formatDateTime, formatRelative, severityColor, severityLabel, statusColor, statusLabel, levelColor, roleLabel, responseActionLabel } from "@/lib/utils";
import { ArrowLeft, Bot, CheckCircle, XCircle, RotateCcw, Plus, GitBranch, Clock3 } from "lucide-react";

interface Incident {
  id: number; title: string; severity: string; status: string;
  riskScore: number; confidence: number; affectedEntities: any[];
  summary: string; createdAt: string; updatedAt: string; closedAt: string | null;
  verdict: string;
}
interface TimelineEvent { id: number; eventId: string; eventType: string; sourceSystem: string; eventTime: string; ingestionTime: string; processedAt: string | null; riskLevel: string | null; riskScore: number | null; confidence: number | null; evidence: string[]; entities: { type: string; reference: string }[]; traceId: string | null }
interface Evidence { id: number; type: string; content: any; source: string; collectedAt: string; hash: string }
interface ActionDto {
  id: number; actionType: string; level: string; targetResource: string;
  reasonCodes: string[]; riskLevel: string; approvalState: string; executionState: string;
  requestedBy: string; createdAt: string; executedAt: string | null; verifiedAt: string | null;
}
interface AISession { id: number; status: string; messages: any[]; tokenUsed: number; createdAt: string }
interface Agent { id: number; name: string; role: string }

export default function IncidentDetailPage() {
  const params = useParams();
  const router = useRouter();
  const id = Number(params.id);

  const [inc, setInc] = useState<Incident | null>(null);
  const [evidence, setEvidence] = useState<Evidence[]>([]);
  const [actions, setActions] = useState<ActionDto[]>([]);
  const [aiSessions, setAiSessions] = useState<AISession[]>([]);
  const [agents, setAgents] = useState<Agent[]>([]);
  const [timeline, setTimeline] = useState<TimelineEvent[]>([]);
  const [loading, setLoading] = useState(true);

  const [showEvidence, setShowEvidence] = useState(false);
  const [evType, setEvType] = useState("note");
  const [evTitle, setEvTitle] = useState("");
  const [evDescription, setEvDescription] = useState("");
  const [evReference, setEvReference] = useState("");
  const [evSource, setEvSource] = useState("เจ้าหน้าที่ตรวจสอบ");
  const [toast, setToast] = useState<{ msg: string; type: "success" | "error" } | null>(null);

  const [aiAgentId, setAiAgentId] = useState<number | null>(null);
  const [aiQuestion, setAiQuestion] = useState("วิเคราะห์ incident นี้และสรุปหลักฐาน");
  const [aiAnswer, setAiAnswer] = useState<string | null>(null);
  const [aiLoading, setAiLoading] = useState(false);

  async function load() {
    try {
      const [i, ev, ac, sess, ags, eventTimeline] = await Promise.all([
        api.get<Incident>(`/incidents/${id}`),
        api.get<Evidence[]>(`/incidents/${id}/evidence`),
        api.get<ActionDto[]>(`/incidents/${id}/actions`),
        api.get<AISession[]>(`/ai/incidents/${id}/sessions`),
        api.get<Agent[]>(`/ai-agents`),
        api.get<TimelineEvent[]>(`/incidents/${id}/timeline`),
      ]);
      setInc(i); setEvidence(ev); setActions(ac); setAiSessions(sess); setAgents(ags); setTimeline(eventTimeline);
      if (!aiAgentId && ags.length > 0) setAiAgentId(ags[0].id);
    } catch (e) {
    } finally { setLoading(false); }
  }
  useEffect(() => { load(); }, [id]);

  async function updateStatus(status: string) {
    if (!inc) return;
    try {
      const updated = await api.patch<Incident>(`/incidents/${id}`, { status });
      setInc(updated);
    } catch {}
  }

  async function updateVerdict(verdict: string) {
    if (!inc) return;
    try {
      const updated = await api.patch<Incident>(`/incidents/${id}`, { verdict });
      setInc(updated);
      setToast({ msg: "บันทึกผลทบทวนเหตุการณ์แล้ว", type: "success" });
    } catch (e: any) { setToast({ msg: e.message || "บันทึกผลทบทวนไม่สำเร็จ", type: "error" }); }
  }

  async function addEvidence() {
    try {
      const content = { title: evTitle.trim(), description: evDescription.trim(), reference: evReference.trim() };
      await api.post(`/incidents/${id}/evidence`, { type: evType, content, source: evSource });
      setShowEvidence(false);
      setEvTitle(""); setEvDescription(""); setEvReference("");
      setToast({ msg: "บันทึกหลักฐานแล้ว", type: "success" });
      load();
    } catch (e: any) { setToast({ msg: e.message || "บันทึกหลักฐานไม่สำเร็จ", type: "error" }); }
  }

  async function askAI() {
    setAiLoading(true);
    setAiAnswer(null);
    try {
      const r = await api.post<{ answer: string; tokenUsed: number; toolsUsed: string[] }>(
        "/ai/investigations",
        { incidentId: id, agentId: aiAgentId, question: aiQuestion }
      );
      setAiAnswer(r.answer);
      load();
    } catch (e: any) {
      setAiAnswer(`เกิดข้อผิดพลาด: ${e.message}`);
    } finally { setAiLoading(false); }
  }

  async function act(actionId: number, kind: "approve" | "reject" | "verify" | "rollback") {
    try {
      if (kind === "approve") await api.post(`/response-actions/${actionId}/approve`, { approved: true });
      if (kind === "reject") await api.post(`/response-actions/${actionId}/approve`, { approved: false, reason: "rejected by analyst" });
      if (kind === "verify") await api.post(`/response-actions/${actionId}/verify`);
      if (kind === "rollback") await api.post(`/response-actions/${actionId}/rollback`);
      load();
    } catch {}
  }

  if (loading) return <LoadingState label="กำลังโหลดรายละเอียดเหตุการณ์" rows={4} />;
  if (!inc) return <Card><EmptyState title="ไม่พบ incident" /></Card>;

  return (
    <div>
      {toast && <Toast message={toast.msg} type={toast.type} onClose={() => setToast(null)} />}
      <PageHeader
        title={`เหตุการณ์ #${inc.id}`}
        subtitle={inc.title}
        action={<Button variant="ghost" onClick={() => router.push("/incidents")}><ArrowLeft size={14} /> ย้อนกลับ</Button>}
      />

      {/* Overview */}
      <Card className="mb-4">
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-4">
          <div><div className="text-xs text-slate-400">ระดับความรุนแรง</div><Badge className={severityColor(inc.severity)}>{severityLabel(inc.severity)}</Badge></div>
          <div><div className="text-xs text-slate-400">สถานะ</div><Badge className={statusColor(inc.status)}>{statusLabel(inc.status)}</Badge></div>
          <div><div className="text-xs text-slate-400">คะแนนคัดกรองเบื้องต้น</div>{inc.riskScore != null && inc.confidence != null && inc.summary && timeline.some((event) => event.evidence.length > 0) ? <><div className="text-lg font-semibold">{inc.riskScore} / 100</div><div className="text-[10px] text-warn">ไม่ใช่ข้อสรุป ต้องตรวจหลักฐาน</div></> : <div className="text-xs text-slate-500">ยังไม่มีหลักฐานประกอบครบ</div>}</div>
          <div><div className="text-xs text-slate-400">ความเชื่อมั่น</div><div className="text-lg font-semibold">{inc.confidence != null ? `${(inc.confidence * 100).toFixed(0)}%` : "—"}</div></div>
        </div>
        <div className="grid grid-cols-2 gap-4 text-sm">
          <div><div className="text-xs text-slate-400 mb-1">เหตุผลและหลักฐานประกอบ</div><div className="text-slate-200">{inc.summary || "ยังไม่มีคำอธิบายคะแนน"}</div></div>
          <div><div className="text-xs text-slate-400 mb-1">เวลาที่สร้าง</div><div className="text-slate-300">{formatDateTime(inc.createdAt)}</div></div>
        </div>
        {inc.affectedEntities?.length > 0 && (
          <div className="mt-4">
            <div className="text-xs text-slate-400 mb-2">รายการที่เกี่ยวข้อง ({inc.affectedEntities.length})</div>
            <div className="flex flex-wrap gap-2">
              {inc.affectedEntities.map((e, i) => (
                <span key={i} className="badge bg-bg-soft text-slate-300 border-bg-border">
                  {e.type}: <span className="font-mono">{e.reference}</span>
                </span>
              ))}
            </div>
          </div>
        )}
        <div className="mt-4 flex items-center gap-3">
          <span className="text-xs text-slate-400">เปลี่ยนสถานะ:</span>
          <Select value={inc.status} onChange={(e) => updateStatus(e.target.value)} className="w-48 py-1.5">
            <option value="OPEN">เปิดใหม่</option>
            <option value="INVESTIGATING">กำลังตรวจสอบ</option>
            <option value="CONTAINED">ควบคุมแล้ว</option>
            <option value="RESOLVED">แก้ไขแล้ว</option>
            <option value="CLOSED">ปิดเหตุการณ์</option>
          </Select>
        </div>
        <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-bg-border pt-4">
          <span className="text-xs text-slate-500">ผลทบทวนโดยเจ้าหน้าที่:</span>
          <Badge className={inc.verdict === "FALSE_POSITIVE" ? "tone-medium" : inc.verdict === "CONFIRMED_THREAT" ? "tone-critical" : "tone-neutral"}>{inc.verdict === "FALSE_POSITIVE" ? "ผลบวกลวง" : inc.verdict === "CONFIRMED_THREAT" ? "ยืนยันภัยคุกคาม" : "ยังไม่ทบทวน"}</Badge>
          <Button size="sm" variant="secondary" onClick={() => updateVerdict("CONFIRMED_THREAT")}>ยืนยันภัยคุกคาม</Button>
          <Button size="sm" variant="ghost" onClick={() => updateVerdict("FALSE_POSITIVE")}>ทำเครื่องหมายผลบวกลวง</Button>
          {inc.verdict !== "UNREVIEWED" && <Button size="sm" variant="ghost" onClick={() => updateVerdict("UNREVIEWED")}>ล้างผลทบทวน</Button>}
        </div>
      </Card>

      <div className="grid grid-cols-1 xl:grid-cols-2 gap-4 mb-4">
        <Card>
          <CardHeader title="ลำดับเหตุการณ์" subtitle={`${timeline.length} event ที่เชื่อมกับ incident นี้`} action={<Clock3 size={18} className="text-brand" />} />
          {timeline.length === 0 ? <EmptyState title="ยังไม่มี event ที่เชื่อมโยง" subtitle="จะแสดงเมื่อ Rule Engine เชื่อม event เข้ากับเหตุการณ์นี้" /> : <ol className="relative ml-2 space-y-4 border-l border-bg-border pl-5">{timeline.map((event) => <li key={event.id} className="relative"><span className="absolute -left-[1.63rem] top-1 size-3 rounded-full border-2 border-brand bg-bg-card" /><div className="flex flex-wrap items-center justify-between gap-2"><span className="text-sm font-medium text-slate-200">{eventTypeLabel(event.eventType)}</span><span className="text-[10px] text-slate-500">{formatDateTime(event.eventTime)}</span></div><p className="mt-1 text-xs text-slate-500">ต้นทาง {event.sourceSystem || "ไม่ระบุ"} · {event.processedAt ? `ตรวจแล้ว ${formatDateTime(event.processedAt)}` : "รอประมวลผล"}</p>{event.riskScore != null && <div className="mt-2 rounded-lg bg-bg-soft p-2 text-xs">{event.confidence != null && event.evidence.length > 0 ? <><span className="font-medium text-slate-300">คะแนนคัดกรองเบื้องต้น {event.riskScore}/100 · {severityLabel(event.riskLevel)} · ความเชื่อมั่น {Math.round(event.confidence * 100)}% · ไม่ใช่ข้อสรุป</span><ul className="mt-1 list-inside list-disc text-slate-500">{event.evidence.map((item, index) => <li key={index}>{item}</li>)}</ul></> : <p className="text-warn">หลักฐานหรือค่าความเชื่อมั่นไม่ครบ จึงยังสรุปผลคัดกรองไม่ได้</p>}</div>}</li>)}</ol>}
        </Card>
        <Card>
          <CardHeader title="Attack Graph / ความสัมพันธ์ของข้อมูล" subtitle="สรุปจาก entity ที่ connector ส่งมากับ event" action={<GitBranch size={18} className="text-brand" />} />
          {timeline.length === 0 ? <EmptyState title="ยังสร้างกราฟไม่ได้" subtitle="ต้องมี event และ entity ที่เชื่อมโยงอย่างน้อยหนึ่งรายการ" /> : <div className="space-y-3">{timeline.map((event) => <div key={event.id} className="rounded-xl border border-bg-border bg-bg-soft p-3"><div className="flex flex-wrap items-center gap-2"><span className="rounded-lg bg-brand/10 px-2.5 py-1 text-xs font-medium text-brand-dark">{eventTypeLabel(event.eventType)}</span><span className="text-xs text-slate-500">เชื่อมไปยัง</span></div>{event.entities.length ? <div className="mt-2 flex flex-wrap gap-2">{event.entities.map((entity, index) => <span key={`${entity.type}-${entity.reference}-${index}`} className="badge bg-bg-card text-slate-300">{entity.type}: {entity.reference}</span>)}</div> : <p className="mt-2 text-xs text-slate-500">event นี้ไม่มี entity ที่รายงาน</p>}</div>)}<p className="text-[11px] text-slate-500">กราฟนี้แสดงความสัมพันธ์จาก event ที่เก็บจริง ยังไม่ใช่การวิเคราะห์ attack graph ข้ามระบบภายนอก</p></div>}
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {/* Evidence */}
        <Card>
          <CardHeader
            title="หลักฐาน"
            subtitle={`${evidence.length} รายการ — hash SHA-256 ตรวจการแก้ไขได้`}
            action={<Button size="sm" onClick={() => setShowEvidence(true)}><Plus size={14} /> เพิ่ม</Button>}
          />
          {evidence.length === 0 ? <EmptyState title="ยังไม่มีหลักฐาน" /> : (
            <div className="space-y-3">
              {evidence.map((e) => (
                <div key={e.id} className="border border-bg-border rounded-lg p-3">
                  <div className="flex items-center justify-between mb-1">
                    <Badge className="bg-bg-soft text-slate-300 border-bg-border">{({note:"บันทึกข้อความ", screenshot:"ภาพหน้าจอ", log:"บันทึกระบบ", ioc:"ข้อมูลเฝ้าระวัง", analysis:"ผลวิเคราะห์"} as Record<string,string>)[e.type] || e.type}</Badge>
                    <span className="text-xs text-slate-500">{formatRelative(e.collectedAt)}</span>
                  </div>
                  <dl className="mt-2 space-y-1 rounded-lg bg-bg-soft p-3">
                    {Object.entries(e.content || {}).map(([key, value]) => <div key={key} className="grid grid-cols-[7rem_1fr] gap-2 text-xs"><dt className="text-slate-500">{({title:"หัวข้อ",description:"รายละเอียด",reference:"เลขอ้างอิง",text:"ข้อความ"} as Record<string,string>)[key] || key}</dt><dd className="break-words text-slate-300">{typeof value === "string" || typeof value === "number" ? value : JSON.stringify(value)}</dd></div>)}
                  </dl>
                  <div className="text-[10px] text-slate-500 mt-1 font-mono truncate">hash: {e.hash}</div>
                </div>
              ))}
            </div>
          )}
        </Card>

        {/* AI Investigation */}
        <Card>
          <CardHeader title="ผู้ช่วยวิเคราะห์เหตุการณ์" subtitle="สรุปข้อมูลด้วย AI โดยไม่มีสิทธิ์สั่งการระบบโดยตรง" action={<Bot size={18} className="text-brand-light" />} />
          <div className="space-y-3">
            <Select label="ผู้ช่วยวิเคราะห์" value={aiAgentId ?? ""} onChange={(e) => setAiAgentId(Number(e.target.value))}>
              {agents.map((a) => <option key={a.id} value={a.id}>{a.name} ({roleLabel(a.role)})</option>)}
            </Select>
            <Input label="คำถาม" value={aiQuestion} onChange={(e) => setAiQuestion(e.target.value)} />
            <Button onClick={askAI} disabled={aiLoading} variant="primary">
              {aiLoading ? "กำลังวิเคราะห์..." : "เริ่มวิเคราะห์"}
            </Button>
            {aiAnswer && (
              <pre className="text-xs text-slate-200 bg-bg-soft border border-bg-border rounded-lg p-3 whitespace-pre-wrap max-h-72 overflow-y-auto">{aiAnswer}</pre>
            )}
            {aiSessions.length > 0 && (
              <div>
                <div className="text-xs text-slate-400 mt-3 mb-2">ประวัติการวิเคราะห์</div>
                {aiSessions.slice(0, 3).map((s) => (
                  <div key={s.id} className="text-xs text-slate-400 border-t border-bg-border py-1">
                    #{s.id} · {statusLabel(s.status)} · หน่วยประมวลผล {s.tokenUsed} · {formatRelative(s.createdAt)}
                  </div>
                ))}
              </div>
            )}
          </div>
        </Card>
      </div>

      {/* Response actions */}
      <Card className="mt-4">
        <CardHeader title="รายการตอบสนองต่อเหตุการณ์" subtitle={`${actions.length} รายการ — การดำเนินการระดับสูงต้องได้รับอนุมัติ`} />
        {actions.length === 0 ? <EmptyState title="ยังไม่มี action" subtitle="เมื่อ incident ถูกสร้าง Response Engine จะประเมินนโยบายและสร้าง action ตามระดับ L0–L4" /> : (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>การตอบสนอง</th><th>ระดับ</th><th>การอนุมัติ</th><th>ผลดำเนินการ</th><th>ผลยืนยัน</th><th>เหตุผล</th><th>เวลา</th><th>การจัดการ</th></tr></thead>
              <tbody>
                {actions.map((a) => (
                  <tr key={a.id}>
                    <td className="font-medium">{responseActionLabel(a.actionType)}</td>
                    <td><Badge className={levelColor(a.level)}>{a.level}</Badge></td>
                    <td><Badge className={statusColor(a.approvalState)}>{statusLabel(a.approvalState)}</Badge></td>
                    <td><Badge className={statusColor(a.executionState)}>{statusLabel(a.executionState)}</Badge></td>
                    <td><Badge className={statusColor(a.verifiedAt ? "COMPLETED" : "PENDING")}>{a.verifiedAt ? "ตรวจสอบแล้ว" : "รอยืนยัน"}</Badge></td>
                    <td className="text-xs text-slate-400 max-w-xs truncate">{a.reasonCodes?.join(", ") || "—"}</td>
                    <td className="text-xs text-slate-400">{formatRelative(a.createdAt)}</td>
                    <td>
                      <div className="flex gap-1">
                        {a.approvalState === "PENDING" && <>
                          <button title="อนุมัติ" onClick={() => act(a.id, "approve")} className="text-ok hover:scale-110"><CheckCircle size={16} /></button>
                          <button title="ปฏิเสธ" onClick={() => act(a.id, "reject")} className="text-danger hover:scale-110"><XCircle size={16} /></button>
                        </>}
                        {a.executionState === "EXECUTED" && !a.verifiedAt && <button title="ยืนยันผล" aria-label="ยืนยันผลการดำเนินการ" onClick={() => act(a.id, "verify")} className="cursor-pointer text-ok hover:scale-110"><CheckCircle size={16} /></button>}
                        {a.executionState === "EXECUTED" && <button title="ย้อนกลับ" aria-label="ย้อนกลับการดำเนินการ" onClick={() => act(a.id, "rollback")} className="cursor-pointer text-purple-400 hover:scale-110"><RotateCcw size={16} /></button>}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {/* Add evidence modal */}
      <Modal open={showEvidence} onClose={() => setShowEvidence(false)} title="เพิ่มหลักฐาน">
        <div className="space-y-4">
          <Select label="ประเภทหลักฐาน" value={evType} onChange={(e) => setEvType(e.target.value)}>
            <option value="note">บันทึกข้อความ</option>
            <option value="screenshot">ภาพหน้าจอ</option>
            <option value="log">บันทึกระบบ</option>
            <option value="ioc">ข้อมูลเฝ้าระวัง</option>
            <option value="analysis">ผลวิเคราะห์</option>
          </Select>
          <Input label="หัวข้อหลักฐาน" value={evTitle} onChange={(e) => setEvTitle(e.target.value)} placeholder="เช่น รายการโอนที่น่าสงสัย" required />
          <Input label="เลขอ้างอิงที่เกี่ยวข้อง (ถ้ามี)" value={evReference} onChange={(e) => setEvReference(e.target.value)} placeholder="เลขธุรกรรม เลขบัญชี หรือรหัสเคส" />
          <Textarea label="รายละเอียด" value={evDescription} onChange={(e) => setEvDescription(e.target.value)} rows={4} placeholder="ระบุสิ่งที่พบและวิธีตรวจสอบ" />
          <Input label="ผู้บันทึก / แหล่งที่มา" value={evSource} onChange={(e) => setEvSource(e.target.value)} required />
          <div className="flex gap-2 justify-end">
            <Button variant="ghost" onClick={() => setShowEvidence(false)}>ยกเลิก</Button>
            <Button onClick={addEvidence}>บันทึก</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
