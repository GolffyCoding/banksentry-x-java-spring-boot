"use client";

import { FormEvent, useEffect, useState } from "react";
import { api, AuthUser, setUser } from "@/lib/api";
import { roleLabel } from "@/lib/utils";
import { Button, Card, PageHeader, Toast, Input, LoadingState } from "@/components/ui";
import { Eye, EyeOff, KeyRound, Save, ShieldCheck, UserRound } from "lucide-react";

export default function ProfilePage() {
  const [user, setCurrentUser] = useState<AuthUser | null>(null);
  const [loading, setLoading] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [displayName, setDisplayName] = useState("");
  const [email, setEmail] = useState("");
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPasswords, setShowPasswords] = useState(false);
  const [toast, setToast] = useState<{ message: string; type: "success" | "error" } | null>(null);

  useEffect(() => {
    api.get<AuthUser>("/auth/me")
      .then((data) => {
        setCurrentUser(data);
        setUser(data);
        setDisplayName(data.displayName || "");
        setEmail(data.email || "");
      })
      .catch((error) => setToast({ message: error.message || "โหลดข้อมูลโปรไฟล์ไม่สำเร็จ", type: "error" }))
      .finally(() => setLoading(false));
  }, []);

  async function saveProfile(event: FormEvent) {
    event.preventDefault();
    setSavingProfile(true);
    try {
      const updated = await api.put<AuthUser>("/auth/profile", { displayName, email });
      setCurrentUser(updated);
      setUser(updated);
      setToast({ message: "บันทึกข้อมูลโปรไฟล์แล้ว", type: "success" });
    } catch (error: any) {
      setToast({ message: error.message || "บันทึกข้อมูลไม่สำเร็จ", type: "error" });
    } finally {
      setSavingProfile(false);
    }
  }

  async function changePassword(event: FormEvent) {
    event.preventDefault();
    if (newPassword.length < 12) {
      setToast({ message: "รหัสผ่านใหม่ต้องมีอย่างน้อย 12 ตัวอักษร", type: "error" });
      return;
    }
    if (newPassword !== confirmPassword) {
      setToast({ message: "รหัสผ่านใหม่และการยืนยันไม่ตรงกัน", type: "error" });
      return;
    }
    setSavingPassword(true);
    try {
      await api.post("/auth/password", { currentPassword, newPassword });
      setCurrentPassword(""); setNewPassword(""); setConfirmPassword("");
      setToast({ message: "เปลี่ยนรหัสผ่านเรียบร้อยแล้ว", type: "success" });
    } catch (error: any) {
      setToast({ message: error.message || "เปลี่ยนรหัสผ่านไม่สำเร็จ", type: "error" });
    } finally {
      setSavingPassword(false);
    }
  }

  if (loading) return <LoadingState label="กำลังโหลดข้อมูลโปรไฟล์" rows={2} />;

  return (
    <div className="space-y-6">
      <PageHeader title="โปรไฟล์ของฉัน" subtitle="จัดการข้อมูลติดต่อและความปลอดภัยของบัญชีผู้ใช้งาน" />
      {toast && <Toast message={toast.message} type={toast.type} onClose={() => setToast(null)} />}

      <div className="grid gap-5 xl:grid-cols-[1.05fr_0.95fr]">
        <Card className="p-0 overflow-hidden">
          <div className="flex items-center gap-3 border-b border-bg-border px-5 py-4">
            <div className="grid size-10 place-items-center rounded-xl bg-brand/10 text-brand"><UserRound size={19} /></div>
            <div><h2 className="font-semibold text-slate-100">ข้อมูลส่วนบุคคล</h2><p className="text-xs text-slate-400 mt-0.5">ข้อมูลที่แสดงในพื้นที่ทำงาน</p></div>
          </div>
          <form onSubmit={saveProfile} className="space-y-4 p-5">
            <Input label="ชื่อที่แสดง" value={displayName} onChange={(event) => setDisplayName(event.target.value)} required autoComplete="name" />
            <Input label="อีเมลสำหรับติดต่อ" type="email" value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="email" />
            <Input label="ชื่อผู้ใช้" value={user?.username || ""} readOnly className="bg-bg-soft/60 text-slate-500" />
            <div className="grid gap-3 sm:grid-cols-2">
              <Input label="บทบาทในระบบ" value={roleLabel(user?.role)} readOnly className="bg-bg-soft/60 text-slate-500" />
              <Input label="หน่วยงาน" value={user?.tenantName || user?.tenantCode || "ส่วนกลาง"} readOnly className="bg-bg-soft/60 text-slate-500" />
            </div>
            <div className="flex justify-end border-t border-bg-border pt-4">
              <Button type="submit" disabled={savingProfile}>
                {savingProfile ? <><span className="size-4 animate-spin rounded-full border-2 border-white/30 border-t-white" /> กำลังบันทึก...</> : <><Save size={16} /> บันทึกข้อมูล</>}
              </Button>
            </div>
          </form>
        </Card>

        <Card className="p-0 overflow-hidden">
          <div className="flex items-center gap-3 border-b border-bg-border px-5 py-4">
            <div className="grid size-10 place-items-center rounded-xl bg-emerald-500/10 text-ok"><ShieldCheck size={19} /></div>
            <div><h2 className="font-semibold text-slate-100">ความปลอดภัย</h2><p className="text-xs text-slate-400 mt-0.5">เปลี่ยนรหัสผ่านของบัญชีนี้</p></div>
          </div>
          <form onSubmit={changePassword} className="space-y-4 p-5">
            <div className="relative">
              <Input label="รหัสผ่านปัจจุบัน" type={showPasswords ? "text" : "password"} value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} required autoComplete="current-password" />
              <button type="button" onClick={() => setShowPasswords((value) => !value)} className="absolute right-2 top-7 rounded-md p-2 text-slate-500 hover:bg-bg-soft hover:text-slate-200" aria-label={showPasswords ? "ซ่อนรหัสผ่าน" : "แสดงรหัสผ่าน"}>
                {showPasswords ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
            <Input label="รหัสผ่านใหม่ (อย่างน้อย 12 ตัวอักษร)" type={showPasswords ? "text" : "password"} value={newPassword} onChange={(event) => setNewPassword(event.target.value)} required minLength={12} autoComplete="new-password" />
            <Input label="ยืนยันรหัสผ่านใหม่" type={showPasswords ? "text" : "password"} value={confirmPassword} onChange={(event) => setConfirmPassword(event.target.value)} required minLength={12} autoComplete="new-password" />
            <div className="rounded-lg bg-bg-soft p-3 text-xs leading-5 text-slate-500">ควรใช้รหัสผ่านที่ไม่ซ้ำกับระบบอื่น และประกอบด้วยตัวอักษร ตัวเลข หรือสัญลักษณ์</div>
            <div className="flex justify-end border-t border-bg-border pt-4">
              <Button type="submit" disabled={savingPassword}>
                {savingPassword ? <><span className="size-4 animate-spin rounded-full border-2 border-white/30 border-t-white" /> กำลังเปลี่ยน...</> : <><KeyRound size={16} /> เปลี่ยนรหัสผ่าน</>}
              </Button>
            </div>
          </form>
        </Card>
      </div>
    </div>
  );
}
