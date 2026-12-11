"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Sidebar from "@/components/Sidebar";
import ThemeToggle from "@/components/ThemeToggle";
import { clearAuth, getUser, api } from "@/lib/api";
import { roleLabel } from "@/lib/utils";
import Link from "next/link";
import { LogOut, UserCircle, RefreshCw, Menu } from "lucide-react";

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [user, setUser] = useState(getUser());
  const [kill, setKill] = useState(false);
  const [ready, setReady] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  useEffect(() => {
    if (!user) {
      router.replace("/");
      return;
    }
    setReady(true);
    api.get<{ killSwitch: boolean }>("/admin/status")
      .then((s) => setKill(s.killSwitch))
      .catch(() => {});
  }, [user, router]);

  if (!ready) {
    return <div className="min-h-screen flex items-center justify-center text-slate-400 text-sm">กำลังโหลด...</div>;
  }

  function logout() {
    // Server-side revocation (H-02): invalidate the token before discarding it client-side.
    // Fire-and-forget — clearAuth + redirect regardless of response (token may already be invalid).
    api.post("/auth/logout", {}).catch(() => {}).finally(() => {
      clearAuth();
      router.replace("/");
    });
  }

  return (
    <div className="flex h-dvh overflow-hidden bg-bg">
      <Sidebar
        tenantName={user?.tenantName}
        role={user?.role}
        killSwitch={kill}
        open={sidebarOpen}
        onClose={() => setSidebarOpen(false)}
      />
      <div className="flex h-dvh min-w-0 flex-1 flex-col md:ml-72">
        <header className="relative z-30 shrink-0 bg-bg/95 backdrop-blur border-b border-bg-border px-4 sm:px-5 py-3 flex items-center justify-between min-w-0">
          <div className="flex items-center gap-3 text-sm min-w-0">
            {/* Hamburger — mobile only */}
            <button
              onClick={() => setSidebarOpen(true)}
              className="md:hidden text-slate-300 hover:text-slate-100 p-2 -ml-2 rounded-lg hover:bg-bg-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40"
              aria-label="เปิดเมนู"
            >
              <Menu size={20} />
            </button>
            <span className="text-slate-400 hidden sm:inline">ผู้ใช้</span>
            <span className="font-semibold text-slate-100 truncate">{user?.displayName || user?.username}</span>
            <span className="badge bg-brand/10 text-brand-dark border-brand/20 text-[10px] shrink-0 hidden sm:inline-block">{roleLabel(user?.role)}</span>
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <ThemeToggle />
            <button
              onClick={() => window.location.reload()}
              className="btn-ghost text-xs px-2.5 py-1.5"
              title="รีเฟรช"
            >
              <RefreshCw size={14} /> <span className="hidden sm:inline">รีเฟรช</span>
            </button>
            <button onClick={logout} className="btn-ghost text-xs px-2.5 py-1.5">
              <LogOut size={14} /> <span className="hidden sm:inline">ออกจากระบบ</span>
            </button>
            <Link href="/profile" className="grid h-9 w-9 place-items-center rounded-xl bg-bg-card text-slate-500 hover:bg-bg-soft hover:text-brand focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40" aria-label="เปิดโปรไฟล์">
              <UserCircle size={19} />
            </Link>
          </div>
        </header>
        <main className="min-h-0 flex-1 overflow-y-auto overscroll-contain p-4 sm:p-6 max-w-[1600px] w-full mx-auto">{children}</main>
      </div>
    </div>
  );
}
