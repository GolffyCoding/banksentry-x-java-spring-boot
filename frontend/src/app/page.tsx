"use client";

import Image from "next/image";
import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { login, APP_NAME } from "@/lib/api";
import { Button } from "@/components/ui";
import ThemeToggle from "@/components/ThemeToggle";
import { ArrowRight, CheckCircle2, Eye, EyeOff, Loader2, LockKeyhole, UserRound } from "lucide-react";

export default function LoginPage() {
  const router = useRouter();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLoading(true);
    setErr(null);
    try {
      await login(username, password);
      router.push("/dashboard");
    } catch (e: any) {
      setErr(e.message || "เข้าสู่ระบบไม่สำเร็จ กรุณาตรวจสอบข้อมูลแล้วลองอีกครั้ง");
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="min-h-screen bg-white lg:grid lg:grid-cols-[1.02fr_0.98fr]">
      <section className="relative hidden lg:flex min-h-screen flex-col justify-between overflow-hidden bg-[#111d46] px-12 py-10 text-white xl:px-16">
        <div className="absolute inset-0 bg-[radial-gradient(circle_at_70%_25%,rgba(99,102,241,0.36),transparent_38%),radial-gradient(circle_at_25%_85%,rgba(14,165,233,0.18),transparent_36%)]" />
        <div className="absolute -right-36 top-24 h-[34rem] w-[34rem] rounded-full border border-white/10" />
        <div className="absolute -right-16 top-44 h-[25rem] w-[25rem] rounded-full border border-white/10" />
        <div className="relative z-10 flex items-center gap-3">
          <Image src="/banksentryx-icon.png" alt="" width={52} height={52} className="rounded-2xl shadow-lg" />
          <div>
            <div className="text-sm font-bold tracking-[0.16em]">BANKSENTRY X</div>
            <div className="mt-1 text-xs text-indigo-100/70">ศูนย์เฝ้าระวังธุรกรรมและความปลอดภัย</div>
          </div>
        </div>

        <div className="relative z-10 max-w-xl py-14">
          <div className="mb-5 inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/10 px-3 py-1.5 text-xs text-indigo-100">
            <span className="size-2 rounded-full bg-emerald-400 shadow-[0_0_0_4px_rgba(52,211,153,0.15)]" />
            แพลตฟอร์มปฏิบัติการธนาคาร
          </div>
          <h1 className="text-4xl font-semibold leading-tight xl:text-5xl">
            ตรวจพบความเสี่ยง
            <span className="block text-cyan-300">ก่อนกระทบธุรกิจ</span>
          </h1>
          <p className="mt-5 max-w-lg text-base leading-7 text-indigo-100/75">
            รวมธุรกรรม เหตุการณ์ และการตอบสนองไว้ในพื้นที่ทำงานเดียว ให้ทีมตรวจสอบสถานการณ์และตัดสินใจได้จากข้อมูลที่ชัดเจน
          </p>
          <div className="mt-9 grid gap-3 sm:grid-cols-2">
            {[
              "ติดตามธุรกรรมและภัยคุกคาม",
              "ตรวจสอบเส้นทางการตอบสนอง",
              "จัดการกฎและนโยบายผ่านหน้าจอ",
              "เก็บประวัติการทำงานเพื่อการตรวจสอบ",
            ].map((item) => (
              <div key={item} className="flex items-start gap-2.5 rounded-xl border border-white/10 bg-white/[0.06] p-3 text-sm text-indigo-50/90">
                <CheckCircle2 className="mt-0.5 shrink-0 text-cyan-300" size={16} />
                <span>{item}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="relative z-10 flex items-center justify-between border-t border-white/10 pt-5 text-xs text-indigo-100/50">
          <span>ระบบสำหรับการปฏิบัติงานและกำกับดูแล</span>
          <span>เวอร์ชัน 1.0.0</span>
        </div>
      </section>

      <section className="relative flex min-h-screen items-center justify-center px-5 py-16 sm:px-10 lg:px-12">
        <div className="fixed right-4 top-4 z-20 lg:right-8 lg:top-8">
          <ThemeToggle compact />
        </div>
        <div className="w-full max-w-md">
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <Image src="/banksentryx-icon.png" alt="" width={48} height={48} className="rounded-xl shadow-sm" />
            <div>
              <div className="text-sm font-bold tracking-wide text-slate-100">BANKSENTRY X</div>
              <div className="mt-1 text-xs text-slate-400">ศูนย์เฝ้าระวังธุรกรรมและความปลอดภัย</div>
            </div>
          </div>

          <div className="mb-7">
            <p className="mb-2 text-sm font-semibold text-brand">ยินดีต้อนรับ</p>
            <h2 className="text-3xl font-semibold tracking-tight text-slate-100">เข้าสู่ระบบ</h2>
            <p className="mt-2 text-sm leading-6 text-slate-400">ใช้บัญชีองค์กรของคุณเพื่อเข้าสู่พื้นที่ปฏิบัติงาน</p>
          </div>

          <form onSubmit={onSubmit} className="rounded-2xl border border-bg-border bg-white p-6 shadow-[0_20px_60px_rgba(15,23,42,0.08)] sm:p-8">
            <div className="mb-6 flex items-center gap-2 rounded-lg border border-sky-200 bg-sky-50 px-3 py-2.5 text-xs leading-5 text-sky-900">
              <LockKeyhole size={15} className="shrink-0 text-sky-700" />
              <span>ระบบตัวอย่างสำหรับสาธิตการทำงานของหน้าจอ</span>
            </div>

            <label className="mb-4 block">
              <span className="label">ชื่อผู้ใช้</span>
              <span className="relative block">
                <UserRound size={17} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500" aria-hidden="true" />
                <input
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  autoComplete="username"
                  required
                  autoFocus
                  className="input h-12 pl-10"
                  placeholder="กรอกชื่อผู้ใช้"
                />
              </span>
            </label>

            <label className="mb-5 block">
              <span className="label">รหัสผ่าน</span>
              <span className="relative block">
                <LockKeyhole size={17} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500" aria-hidden="true" />
                <input
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  type={showPassword ? "text" : "password"}
                  autoComplete="current-password"
                  required
                  className="input h-12 pl-10 pr-12"
                  placeholder="กรอกรหัสผ่าน"
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((value) => !value)}
                  className="absolute right-2 top-1/2 -translate-y-1/2 rounded-md p-2 text-slate-500 hover:bg-bg-border/40 hover:text-slate-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40"
                  aria-label={showPassword ? "ซ่อนรหัสผ่าน" : "แสดงรหัสผ่าน"}
                  title={showPassword ? "ซ่อนรหัสผ่าน" : "แสดงรหัสผ่าน"}
                >
                  {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </span>
            </label>

            {err && (
              <div role="alert" className="mb-4 rounded-lg border border-danger/25 bg-danger/5 px-3.5 py-3 text-sm text-danger">
                {err}
              </div>
            )}

            <Button type="submit" disabled={loading} className="h-12 w-full justify-between px-4">
              <span className="inline-flex items-center gap-2">
                {loading ? <Loader2 className="animate-spin" size={17} /> : <LockKeyhole size={16} />}
                {loading ? "กำลังตรวจสอบบัญชี..." : "เข้าสู่ระบบอย่างปลอดภัย"}
              </span>
              {!loading && <ArrowRight size={17} />}
            </Button>

            <div className="mt-6 rounded-xl border border-bg-border bg-bg-soft/70 p-4">
              <div className="text-xs font-semibold text-slate-200">บัญชีสำหรับทดลองใช้งาน</div>
              <div className="mt-2 flex flex-wrap gap-2">
                {["admin", "soc", "fraud", "aml", "auditor"].map((account) => (
                  <button
                    key={account}
                    type="button"
                    onClick={() => setUsername(account)}
                    className="cursor-pointer rounded-md border border-bg-border bg-bg-card px-2.5 py-1.5 text-xs font-medium text-slate-300 hover:border-brand/35 hover:text-brand-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40"
                  >
                    {account}
                  </button>
                ))}
              </div>
              <p className="mt-2 text-xs text-slate-500">รหัสผ่านตัวอย่าง: password123</p>
            </div>
          </form>

          <p className="mt-5 text-center text-xs text-slate-500">
            {APP_NAME} · บันทึกการเข้าใช้งานเพื่อการตรวจสอบ
          </p>
        </div>
      </section>
    </main>
  );
}
