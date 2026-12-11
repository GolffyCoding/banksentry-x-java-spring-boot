"use client";

import { FormEvent, useEffect, useState } from "react";
import { api } from "@/lib/api";
import { roleLabel, statusLabel } from "@/lib/utils";
import { Button, Card, ConfirmDialog, EmptyState, Input, Modal, PageHeader, Select, Toast, LoadingState, Badge } from "@/components/ui";
import { KeyRound, Pencil, Plus, ShieldCheck, Trash2, UserRoundCog, Users } from "lucide-react";

interface ManagedUser {
  id: number;
  username: string;
  email?: string;
  displayName?: string;
  role: string;
  active: boolean;
  createdAt: string;
}

const ROLE_OPTIONS = ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR", "COMPLIANCE_AUDITOR"];
const ROLE_ACCESS: Record<string, { summary: string; modules: string[] }> = {
  TENANT_ADMIN: { summary: "จัดการผู้ใช้ การตั้งค่า และข้อมูลทั้งหมดของธนาคาร", modules: ["ตั้งค่าระบบ", "ผู้ใช้และสิทธิ์", "เหตุการณ์", "ธุรกรรม", "รายงานตรวจสอบ"] },
  SOC_ANALYST: { summary: "เฝ้าระวังภัยคุกคาม จัดการเหตุการณ์ และทดสอบแหล่งข้อมูล", modules: ["ภัยคุกคามสด", "เหตุการณ์", "ตัวเชื่อมต่อ", "กฎตรวจจับ", "การตอบสนอง"] },
  FRAUD_ANALYST: { summary: "ตรวจสอบธุรกรรมและรูปแบบการทุจริต", modules: ["ธุรกรรม", "เหตุการณ์", "ข่าวกรองภัยคุกคาม", "ผู้ช่วย AI"] },
  AML_INVESTIGATOR: { summary: "ตรวจสอบธุรกรรมที่เกี่ยวข้องกับการฟอกเงิน", modules: ["ธุรกรรม", "เหตุการณ์", "ข่าวกรองภัยคุกคาม", "หลักฐานประกอบ"] },
  COMPLIANCE_AUDITOR: { summary: "อ่านข้อมูลและติดตามประวัติการปฏิบัติงาน", modules: ["แดชบอร์ด", "เหตุการณ์", "ธุรกรรม", "บันทึกตรวจสอบ"] },
};

export default function UsersPage() {
  const [items, setItems] = useState<ManagedUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [showForm, setShowForm] = useState(false);
  const [editing, setEditing] = useState<ManagedUser | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<ManagedUser | null>(null);
  const [filter, setFilter] = useState("");
  const [toast, setToast] = useState<{ message: string; type: "success" | "error" } | null>(null);
  const [displayName, setDisplayName] = useState("");
  const [username, setUsername] = useState("");
  const [email, setEmail] = useState("");
  const [role, setRole] = useState("SOC_ANALYST");
  const [password, setPassword] = useState("");

  async function load() {
    setLoading(true);
    try { setItems(await api.get<ManagedUser[]>("/users")); }
    catch (error: any) { setToast({ message: error.message || "โหลดรายชื่อผู้ใช้ไม่สำเร็จ", type: "error" }); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);

  function openCreate() {
    setEditing(null); setDisplayName(""); setUsername(""); setEmail(""); setRole("SOC_ANALYST"); setPassword(""); setShowForm(true);
  }
  function openEdit(user: ManagedUser) {
    setEditing(user); setDisplayName(user.displayName || ""); setUsername(user.username); setEmail(user.email || ""); setRole(user.role); setPassword(""); setShowForm(true);
  }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (!editing && password.length < 12) {
      setToast({ message: "รหัสผ่านเริ่มต้นต้องมีอย่างน้อย 12 ตัวอักษร", type: "error" });
      return;
    }
    if (editing && password && password.length < 12) {
      setToast({ message: "รหัสผ่านใหม่ต้องมีอย่างน้อย 12 ตัวอักษร", type: "error" });
      return;
    }
    setSaving(true);
    const body = { displayName, username: editing ? undefined : username, email, role, active: true, password: password || undefined };
    try {
      if (editing) await api.put(`/users/${editing.id}`, body);
      else await api.post("/users", body);
      setShowForm(false);
      setToast({ message: editing ? "บันทึกข้อมูลและบทบาทแล้ว" : "เพิ่มผู้ใช้งานแล้ว", type: "success" });
      await load();
    } catch (error: any) {
      setToast({ message: error.message || "บันทึกข้อมูลไม่สำเร็จ", type: "error" });
    } finally { setSaving(false); }
  }

  async function toggleActive(user: ManagedUser) {
    try {
      await api.put(`/users/${user.id}`, { active: !user.active });
      setToast({ message: user.active ? "ปิดการใช้งานบัญชีแล้ว" : "เปิดการใช้งานบัญชีแล้ว", type: "success" });
      await load();
    } catch (error: any) { setToast({ message: error.message || "เปลี่ยนสถานะไม่สำเร็จ", type: "error" }); }
  }

  async function removeUser() {
    if (!confirmDelete) return;
    try {
      await api.del(`/users/${confirmDelete.id}`);
      setToast({ message: "ลบบัญชีผู้ใช้งานแล้ว", type: "success" });
      setConfirmDelete(null);
      await load();
    } catch (error: any) { setToast({ message: error.message || "ลบบัญชีไม่สำเร็จ", type: "error" }); }
  }

  const visible = items.filter((user) => `${user.displayName} ${user.username} ${user.email} ${roleLabel(user.role)}`.toLowerCase().includes(filter.toLowerCase()));
  const activeCount = items.filter((user) => user.active).length;
  const adminCount = items.filter((user) => user.role === "TENANT_ADMIN").length;

  return (
    <div className="space-y-6">
      <PageHeader title="ผู้ใช้และสิทธิ์" subtitle="จัดการบัญชีพนักงานและกำหนดบทบาทตามหน้าที่งาน" action={<Button onClick={openCreate}><Plus size={16} /> เพิ่มผู้ใช้งาน</Button>} />
      {toast && <Toast message={toast.message} type={toast.type} onClose={() => setToast(null)} />}

      <div className="grid gap-4 sm:grid-cols-3">
        <Card className="flex items-center gap-4"><div className="grid size-11 place-items-center rounded-xl bg-brand/10 text-brand"><Users size={20} /></div><div><p className="text-2xl font-semibold text-slate-100">{items.length}</p><p className="text-xs text-slate-500">บัญชีทั้งหมด</p></div></Card>
        <Card className="flex items-center gap-4"><div className="grid size-11 place-items-center rounded-xl bg-emerald-500/10 text-ok"><ShieldCheck size={20} /></div><div><p className="text-2xl font-semibold text-slate-100">{activeCount}</p><p className="text-xs text-slate-500">บัญชีที่เปิดใช้งาน</p></div></Card>
        <Card className="flex items-center gap-4"><div className="grid size-11 place-items-center rounded-xl bg-amber-500/10 text-warn"><UserRoundCog size={20} /></div><div><p className="text-2xl font-semibold text-slate-100">{adminCount}</p><p className="text-xs text-slate-500">ผู้ดูแลธนาคาร</p></div></Card>
      </div>

      <section>
        <div className="mb-3"><h2 className="text-base font-semibold text-slate-100">บทบาทและขอบเขตการทำงาน</h2><p className="mt-1 text-sm text-slate-500">เลือกบทบาทให้ตรงกับหน้าที่ เพื่อให้พนักงานเห็นและจัดการเฉพาะส่วนที่จำเป็น</p></div>
        <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          {ROLE_OPTIONS.map((roleName) => (
            <Card key={roleName} className="p-4">
              <div className="flex items-start justify-between gap-3"><h3 className="text-sm font-semibold text-slate-100">{roleLabel(roleName)}</h3><Badge className="bg-brand/10 text-brand-dark border-brand/20">{items.filter((user) => user.role === roleName).length} คน</Badge></div>
              <p className="mt-2 min-h-10 text-xs leading-5 text-slate-500">{ROLE_ACCESS[roleName].summary}</p>
              <div className="mt-3 flex flex-wrap gap-1.5">{ROLE_ACCESS[roleName].modules.map((module) => <span key={module} className="rounded-md bg-bg-soft px-2 py-1 text-[11px] text-slate-400">{module}</span>)}</div>
            </Card>
          ))}
        </div>
      </section>

      <Card className="p-0 overflow-hidden">
        <div className="flex flex-col gap-3 border-b border-bg-border p-4 sm:flex-row sm:items-center sm:justify-between">
          <div><h2 className="font-semibold text-slate-100">บัญชีพนักงาน</h2><p className="mt-1 text-xs text-slate-500">เปลี่ยนบทบาท สถานะ และข้อมูลบัญชีได้จากหน้านี้</p></div>
          <input className="input h-10 w-full sm:max-w-xs" placeholder="ค้นหาชื่อ อีเมล หรือบทบาท" value={filter} onChange={(event) => setFilter(event.target.value)} aria-label="ค้นหาบัญชีผู้ใช้" />
        </div>
        {loading ? <div className="p-4"><LoadingState label="กำลังโหลดรายชื่อพนักงาน" rows={4} /></div> : visible.length === 0 ? <EmptyState title="ไม่พบผู้ใช้งาน" subtitle="ลองเปลี่ยนคำค้นหา หรือเพิ่มบัญชีใหม่" /> : (
          <div className="table-wrap"><table className="table min-w-[760px]">
            <thead><tr><th>พนักงาน</th><th>ชื่อผู้ใช้</th><th>บทบาท</th><th>สถานะ</th><th>การจัดการ</th></tr></thead>
            <tbody>{visible.map((user) => (
              <tr key={user.id}>
                <td><div className="font-medium text-slate-100">{user.displayName || "ไม่ระบุชื่อ"}</div><div className="mt-1 text-xs text-slate-500">{user.email || "ไม่ระบุอีเมล"}</div></td>
                <td className="font-mono text-xs text-slate-400">{user.username}</td>
                <td><Badge className="bg-brand/10 text-brand-dark border-brand/20">{roleLabel(user.role)}</Badge></td>
                <td><Badge className={user.active ? "bg-emerald-500/10 text-ok border-emerald-500/25" : "bg-slate-500/10 text-slate-500 border-slate-500/20"}>{statusLabel(user.active ? "ACTIVE" : "INACTIVE")}</Badge></td>
                <td><div className="flex items-center gap-1">
                  <Button size="sm" variant="secondary" onClick={() => openEdit(user)}><Pencil size={14} /> แก้ไข</Button>
                  <Button size="sm" variant="ghost" onClick={() => toggleActive(user)}>{user.active ? "ปิดใช้" : "เปิดใช้"}</Button>
                  <button type="button" onClick={() => setConfirmDelete(user)} className="rounded-lg p-2 text-danger hover:bg-danger/10" aria-label={`ลบบัญชี ${user.displayName || user.username}`}><Trash2 size={15} /></button>
                </div></td>
              </tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>

      <Modal open={showForm} onClose={() => setShowForm(false)} title={editing ? "แก้ไขผู้ใช้งานและสิทธิ์" : "เพิ่มผู้ใช้งาน"} size="md">
        <form onSubmit={save} className="space-y-4">
          <Input label="ชื่อและนามสกุล" value={displayName} onChange={(event) => setDisplayName(event.target.value)} required autoComplete="name" />
          <div className="grid gap-4 sm:grid-cols-2">
            <Input label="ชื่อผู้ใช้" value={username} onChange={(event) => setUsername(event.target.value)} required disabled={!!editing} autoComplete="username" />
            <Input label="อีเมล" type="email" value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="email" />
          </div>
          <Select label="บทบาทและสิทธิ์การใช้งาน" value={role} onChange={(event) => setRole(event.target.value)}>
            {ROLE_OPTIONS.map((option) => <option key={option} value={option}>{roleLabel(option)}</option>)}
          </Select>
          <div className="rounded-xl border border-brand/15 bg-brand/5 p-3 text-xs leading-5 text-slate-400">{ROLE_ACCESS[role]?.summary}<div className="mt-2 font-medium text-brand-dark">ใช้ได้กับ: {ROLE_ACCESS[role]?.modules.join(" · ")}</div></div>
          <Input label={editing ? "ตั้งรหัสผ่านใหม่ (เว้นว่างถ้าไม่เปลี่ยน)" : "รหัสผ่านเริ่มต้น (อย่างน้อย 12 ตัวอักษร)"} type="password" value={password} onChange={(event) => setPassword(event.target.value)} required={!editing} minLength={password ? 12 : undefined} autoComplete="new-password" />
          <p className="text-xs text-slate-500">รหัสผ่านสำหรับบัญชีใหม่จะแจ้งให้พนักงานผ่านช่องทางที่องค์กรกำหนด</p>
          <div className="flex flex-col-reverse gap-2 border-t border-bg-border pt-4 sm:flex-row sm:justify-end">
            <Button variant="secondary" type="button" onClick={() => setShowForm(false)}>ยกเลิก</Button>
            <Button type="submit" disabled={saving}>{saving ? "กำลังบันทึก..." : <><KeyRound size={15} /> {editing ? "บันทึกการเปลี่ยนแปลง" : "สร้างบัญชีผู้ใช้"}</>}</Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={!!confirmDelete}
        onClose={() => setConfirmDelete(null)}
        onConfirm={removeUser}
        title="ลบบัญชีผู้ใช้งาน"
        message={`ยืนยันลบบัญชี ${confirmDelete?.displayName || confirmDelete?.username || ""}? การลบนี้ไม่สามารถย้อนกลับได้`}
        confirmLabel="ลบบัญชี"
      />
    </div>
  );
}
