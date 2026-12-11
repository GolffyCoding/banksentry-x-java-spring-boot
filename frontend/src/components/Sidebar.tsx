"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import Image from "next/image";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";
import {
  Activity, AlertTriangle, Bot, ChevronDown, ClipboardCheck, FlaskConical, GitBranch,
  CreditCard, LayoutDashboard, Network, Search, Settings, Shield, ShieldCheck, UserRound, Users, X, Zap,
} from "lucide-react";

const NAV = [
  {
    id: "overview",
    section: "ภาพรวม",
    items: [
      { href: "/dashboard", label: "แดชบอร์ด", icon: LayoutDashboard },
    ],
  },
  {
    id: "account",
    section: "บัญชีของฉัน",
    items: [
      { href: "/profile", label: "โปรไฟล์และความปลอดภัย", icon: UserRound },
    ],
  },
  {
    id: "operations",
    section: "ติดตามและตอบสนอง",
    items: [
      { href: "/live-threats", label: "ภัยคุกคามสด", icon: Activity, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
      { href: "/transactions", label: "ธุรกรรม", icon: CreditCard, roles: ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR", "COMPLIANCE_AUDITOR"] },
      { href: "/incidents", label: "เหตุการณ์", icon: AlertTriangle, roles: ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR", "COMPLIANCE_AUDITOR"] },
      { href: "/response", label: "ศูนย์ตอบสนอง", icon: Zap, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
    ],
  },
  {
    id: "investigation",
    section: "สืบสวนและวิเคราะห์",
    items: [
      { href: "/threat-intel", label: "ข่าวกรองภัยคุกคาม", icon: Network, roles: ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR"] },
      { href: "/audit", label: "บันทึกตรวจสอบ", icon: ClipboardCheck, roles: ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR", "COMPLIANCE_AUDITOR"] },
      { href: "/ai-agents", label: "ผู้ช่วย AI", icon: Bot, roles: ["TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR"] },
      { href: "/security-lab", label: "ห้องทดลองความปลอดภัย", icon: FlaskConical, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
      { href: "/security-posture", label: "มาตรฐานและความปลอดภัย", icon: ShieldCheck, roles: ["TENANT_ADMIN", "SOC_ANALYST", "COMPLIANCE_AUDITOR"] },
    ],
  },
  {
    id: "configuration",
    section: "ตั้งค่าระบบ",
    items: [
      { href: "/rules", label: "กฎตรวจจับ", icon: Shield, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
      { href: "/policies", label: "นโยบายตอบสนอง", icon: ShieldCheck, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
      { href: "/connectors", label: "ตัวเชื่อมต่อ", icon: GitBranch, roles: ["TENANT_ADMIN", "SOC_ANALYST"] },
      { href: "/settings", label: "ตั้งค่าทั่วไป", icon: Settings, roles: ["TENANT_ADMIN"] },
      { href: "/users", label: "ผู้ใช้และสิทธิ์", icon: Users, roles: ["TENANT_ADMIN"] },
    ],
  },
];

export default function Sidebar({
  tenantName,
  role,
  killSwitch,
  open = false,
  onClose,
}: {
  tenantName?: string;
  role?: string;
  killSwitch?: boolean;
  open?: boolean;
  onClose?: () => void;
}) {
  const pathname = usePathname();
  const [query, setQuery] = useState("");
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});
  const normalizedQuery = query.trim().toLocaleLowerCase("th-TH");

  useEffect(() => {
    const activeGroup = NAV.find((group) =>
      group.items.some((item) => pathname === item.href || pathname?.startsWith(item.href + "/"))
    );
    if (activeGroup) {
      setCollapsed((current) => ({ ...current, [activeGroup.id]: false }));
    }
  }, [pathname]);

  const filteredGroups = NAV.map((group) => ({
    ...group,
    items: group.items.filter((item) => {
      const allowedRoles = "roles" in item ? item.roles as string[] : undefined;
      return (!allowedRoles || allowedRoles.includes(role || "")) &&
        (!normalizedQuery || `${item.label} ${group.section}`.toLocaleLowerCase("th-TH").includes(normalizedQuery));
    }),
  })).filter((group) => group.items.length > 0);

  return (
    <>
      {open && (
        <button
          type="button"
          className="fixed inset-0 z-40 bg-slate-900/35 backdrop-blur-[2px] md:hidden"
          onClick={onClose}
          aria-label="ปิดเมนู"
        />
      )}
      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-50 w-72 shrink-0 bg-bg-card border-r border-bg-border flex flex-col h-dvh",
          "transform transition-transform duration-200 ease-in-out md:translate-x-0 shadow-xl md:shadow-none",
          open ? "translate-x-0" : "-translate-x-full"
        )}
        aria-label="เมนูหลัก"
      >
        <div className="px-5 py-4 border-b border-bg-border flex items-center gap-3 min-h-[76px]">
          <Image src="/banksentryx-icon.png" alt="" width={42} height={42} className="rounded-xl shrink-0 shadow-sm" />
          <div className="leading-tight flex-1 min-w-0">
            <div className="text-sm font-bold tracking-wide text-slate-100">BANKSENTRY X</div>
            <div className="text-xs text-slate-400 truncate mt-1">{tenantName || "พื้นที่ทำงาน"}</div>
          </div>
          <button
            onClick={onClose}
            className="md:hidden text-slate-400 hover:text-slate-100 p-2 rounded-lg hover:bg-bg-soft focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40"
            aria-label="ปิดเมนู"
          >
            <X size={18} />
          </button>
        </div>

        <div className="px-4 py-3 border-b border-bg-border/70">
          <label className="relative block">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-500" size={16} aria-hidden="true" />
            <input
              type="search"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="ค้นหาเมนู..."
              aria-label="ค้นหาเมนู"
              className="input h-10 pl-9 pr-3 text-sm bg-bg-soft"
            />
          </label>
        </div>

        {killSwitch && (
          <div className="mx-4 mt-3 rounded-lg border border-danger/30 bg-danger/5 px-3 py-2.5 text-xs font-medium text-danger flex items-center gap-2">
            <Shield className="size-4 shrink-0" />
            <span>Kill Switch ทำงานอยู่</span>
          </div>
        )}

        <nav className="flex-1 overflow-y-auto py-3 px-3 space-y-2" aria-label="หน้าต่าง ๆ">
          {filteredGroups.map((group) => {
            const expanded = normalizedQuery.length > 0 || !collapsed[group.id];
            return (
              <section key={group.id} className="rounded-xl">
                <button
                  type="button"
                  onClick={() => setCollapsed((current) => ({ ...current, [group.id]: !current[group.id] }))}
                  className="w-full flex items-center justify-between px-3 py-2.5 text-left text-xs font-semibold tracking-wide text-slate-500 hover:text-slate-300 rounded-lg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40"
                  aria-expanded={expanded}
                >
                  <span>{group.section}</span>
                  <ChevronDown className={cn("size-4 transition-transform", expanded && "rotate-180")} />
                </button>
                {expanded && (
                  <div className="space-y-1 pb-1">
                    {group.items.map((item) => {
                      const active = pathname === item.href || pathname?.startsWith(item.href + "/");
                      const Icon = item.icon;
                      return (
                        <Link
                          key={item.href}
                          href={item.href}
                          onClick={onClose}
                          aria-current={active ? "page" : undefined}
                          className={cn(
                            "relative flex items-center gap-3 min-h-11 px-3 rounded-xl text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40",
                            active
                              ? "bg-brand/10 text-brand-dark font-semibold border border-brand/20 shadow-sm"
                              : "text-slate-300 border border-transparent hover:bg-bg-soft hover:text-slate-100"
                          )}
                        >
                          {active && <span className="absolute left-0 top-2 bottom-2 w-1 rounded-r-full bg-brand" aria-hidden="true" />}
                          <Icon size={18} className="shrink-0" aria-hidden="true" />
                          <span className="truncate">{item.label}</span>
                        </Link>
                      );
                    })}
                  </div>
                )}
              </section>
            );
          })}
          {filteredGroups.length === 0 && (
            <p className="px-3 py-6 text-sm text-slate-400 text-center">ไม่พบเมนูที่ค้นหา</p>
          )}
        </nav>

        <div className="px-5 py-3 border-t border-bg-border text-xs text-slate-500">
          BANKSENTRY X · เวอร์ชัน 1.0.0
        </div>
      </aside>
    </>
  );
}
