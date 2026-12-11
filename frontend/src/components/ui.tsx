"use client";

import { ReactNode, ButtonHTMLAttributes, InputHTMLAttributes, SelectHTMLAttributes, TextareaHTMLAttributes, useEffect, useRef, useState } from "react";
import { cn } from "@/lib/utils";
import { AlertTriangle, CalendarDays, CheckCircle2, Info, Loader2, X } from "lucide-react";

// ---------- Button ----------
type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "danger" | "ghost";
  size?: "sm" | "md";
};
export function Button({ variant = "primary", size = "md", className, children, ...rest }: ButtonProps) {
  const variants: Record<string, string> = {
    primary: "btn-primary", secondary: "btn-secondary", danger: "btn-danger", ghost: "btn-ghost",
  };
  return (
    <button className={cn("cursor-pointer", variants[variant], size === "sm" && "px-3 py-1.5 text-xs", className)} {...rest}>
      {children}
    </button>
  );
}

// ---------- Card ----------
export function Card({ className, children }: { className?: string; children: ReactNode }) {
  return <div className={cn("card p-5", className)}>{children}</div>;
}
export function CardHeader({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return (
    <div className="flex items-start justify-between mb-4">
      <div>
        <h3 className="text-base font-semibold text-slate-100">{title}</h3>
        {subtitle && <p className="text-xs text-slate-400 mt-0.5">{subtitle}</p>}
      </div>
      {action}
    </div>
  );
}

// ---------- Input ----------
export function Input({ label, className, ...rest }: InputHTMLAttributes<HTMLInputElement> & { label?: string }) {
  return (
    <label className="block">
      {label && <span className="label">{label}</span>}
      <input className={cn("input", className)} {...rest} />
    </label>
  );
}

export function Textarea({ label, className, ...rest }: TextareaHTMLAttributes<HTMLTextAreaElement> & { label?: string }) {
  return (
    <label className="block">
      {label && <span className="label">{label}</span>}
      <textarea className={cn("input", className)} rows={3} {...rest} />
    </label>
  );
}

export function Select({ label, className, children, ...rest }: SelectHTMLAttributes<HTMLSelectElement> & { label?: string }) {
  return (
    <label className="block">
      {label && <span className="label">{label}</span>}
      <select className={cn("input", className)} {...rest}>{children}</select>
    </label>
  );
}

export function DateTimeField({ label, hint, className, ...rest }: InputHTMLAttributes<HTMLInputElement> & { label: string; hint?: string }) {
  return (
    <label className="block">
      <span className="label">{label}</span>
      <span className="relative block">
        <CalendarDays size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-500 pointer-events-none" aria-hidden="true" />
        <input type="datetime-local" className={cn("input h-11 pl-10", className)} {...rest} />
      </span>
      {hint && <span className="mt-1 block text-xs text-slate-500">{hint}</span>}
    </label>
  );
}

// ---------- Badge ----------
export function Badge({ children, className }: { children: ReactNode; className?: string }) {
  return <span className={cn("badge", className)}>{children}</span>;
}

// ---------- Modal ----------
export function Modal({ open, onClose, title, children, size = "md" }: {
  open: boolean; onClose: () => void; title: string; children: ReactNode; size?: "sm" | "md" | "lg";
}) {
  const panelRef = useRef<HTMLDivElement>(null);
  const closeRef = useRef(onClose);
  closeRef.current = onClose;
  useEffect(() => {
    if (!open) return;
    const previousFocus = document.activeElement as HTMLElement | null;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const firstFocusable = panelRef.current?.querySelector<HTMLElement>("button, input, select, textarea, a[href], [tabindex]:not([tabindex='-1'])");
    firstFocusable?.focus();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") { closeRef.current(); return; }
      if (e.key !== "Tab" || !panelRef.current) return;
      const focusable = Array.from(panelRef.current.querySelectorAll<HTMLElement>("button:not(:disabled), input:not(:disabled), select:not(:disabled), textarea:not(:disabled), a[href], [tabindex]:not([tabindex='-1'])"));
      if (!focusable.length) { e.preventDefault(); panelRef.current.focus(); return; }
      const first = focusable[0]; const last = focusable[focusable.length - 1];
      if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
      else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
    };
    window.addEventListener("keydown", onKey);
    return () => {
      window.removeEventListener("keydown", onKey);
      document.body.style.overflow = previousOverflow;
      previousFocus?.focus?.();
    };
  }, [open]);

  if (!open) return null;
  const sizes = { sm: "max-w-md", md: "max-w-2xl", lg: "max-w-4xl" };
  const titleId = `dialog-${title.replace(/[^a-z0-9ก-๙]+/gi, "-").toLowerCase()}`;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-6 bg-slate-900/45 backdrop-blur-sm" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <div
        ref={panelRef}
        className={cn("card w-full max-h-[calc(100vh-1.5rem)] sm:max-h-[90vh] overflow-y-auto shadow-2xl", sizes[size])}
        onMouseDown={(event) => event.stopPropagation()}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
      >
        <div className="sticky top-0 z-10 flex items-center justify-between gap-4 px-5 py-4 border-b border-bg-border bg-bg-card">
          <h3 id={titleId} className="text-base font-semibold text-slate-100">{title}</h3>
          <button type="button" onClick={onClose} className="rounded-lg p-2 text-slate-400 hover:bg-bg-soft hover:text-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand/40" aria-label="ปิดหน้าต่าง">
            <X size={18} />
          </button>
        </div>
        <div className="p-5">{children}</div>
      </div>
    </div>
  );
}

export function ConfirmDialog({ open, onClose, onConfirm, title, message, confirmLabel = "ยืนยัน", danger = true }: {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void | Promise<void>;
  title: string;
  message: string;
  confirmLabel?: string;
  danger?: boolean;
}) {
  const [busy, setBusy] = useState(false);
  if (!open) return null;
  async function confirm() {
    setBusy(true);
    try {
      await onConfirm();
      onClose();
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal open={open} onClose={onClose} title={title} size="sm">
      <div className="flex gap-3">
        <div className={cn("grid size-10 shrink-0 place-items-center rounded-full", danger ? "bg-danger/10 text-danger" : "bg-brand/10 text-brand")}>
          <AlertTriangle size={19} />
        </div>
        <p className="pt-1 text-sm leading-6 text-slate-300">{message}</p>
      </div>
      <div className="mt-7 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <Button variant="secondary" onClick={onClose} disabled={busy}>ยกเลิก</Button>
        <Button variant={danger ? "danger" : "primary"} onClick={confirm} disabled={busy}>
          {busy ? <><Loader2 size={15} className="animate-spin" /> กำลังดำเนินการ...</> : confirmLabel}
        </Button>
      </div>
    </Modal>
  );
}

export function LoadingState({ label = "กำลังโหลดข้อมูล", rows = 3 }: { label?: string; rows?: number }) {
  return (
    <div role="status" aria-live="polite" aria-busy="true" className="rounded-xl border border-bg-border bg-bg-card p-5">
      <div className="mb-4 flex items-center gap-2 text-sm font-medium text-slate-300">
        <Loader2 size={16} className="animate-spin text-brand" /> {label}...
      </div>
      <div className="space-y-3" aria-hidden="true">
        {Array.from({ length: rows }, (_, index) => (
          <div key={index} className="flex items-center gap-3">
            <div className="size-9 animate-pulse rounded-lg bg-bg-soft" />
            <div className="flex-1 space-y-2">
              <div className={cn("h-3 animate-pulse rounded bg-bg-soft", index % 2 ? "w-1/2" : "w-3/4")} />
              <div className="h-2 w-2/5 animate-pulse rounded bg-bg-soft" />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

// ---------- Toast ----------
export function Toast({ message, type = "info", onClose }: { message: string; type?: "info" | "success" | "error"; onClose: () => void }) {
  useEffect(() => {
    const t = setTimeout(onClose, 4000);
    return () => clearTimeout(t);
  }, [onClose]);
  const colors = {
    info: "bg-info/10 border-info/25 text-info",
    success: "bg-ok/10 border-ok/25 text-ok",
    error: "bg-danger/10 border-danger/25 text-danger",
  };
  const Icon = type === "success" ? CheckCircle2 : type === "error" ? AlertTriangle : Info;
  return (
    <div role={type === "error" ? "alert" : "status"} aria-live={type === "error" ? "assertive" : "polite"} className={cn("fixed top-4 right-4 z-[70] flex items-start gap-3 rounded-xl border px-4 py-3.5 shadow-lg max-w-md bg-bg-card", colors[type])}>
      <Icon size={17} className="mt-0.5 shrink-0" />
      <div className="flex items-start gap-3">
        <span className="text-sm">{message}</span>
        <button type="button" onClick={onClose} className="cursor-pointer rounded p-1 text-current opacity-70 hover:bg-bg-soft hover:opacity-100" aria-label="ปิดข้อความ"><X size={14} /></button>
      </div>
    </div>
  );
}

// ---------- Empty state ----------
export function EmptyState({ title, subtitle }: { title: string; subtitle?: string }) {
  const isLoading = /กำลังโหลด/.test(title);
  return (
    <div role={isLoading ? "status" : undefined} aria-live={isLoading ? "polite" : undefined} className="text-center py-12 text-slate-400">
      {isLoading && <Loader2 className="mx-auto mb-3 animate-spin text-brand" size={22} />}
      <p className="text-sm font-medium">{title}</p>
      {subtitle && <p className="text-xs mt-1">{subtitle}</p>}
    </div>
  );
}

// ---------- Page header ----------
export function PageHeader({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return (
    <div className="flex items-start justify-between mb-6 gap-4 flex-wrap">
      <div>
        <h1 className="text-xl font-semibold text-slate-100">{title}</h1>
        {subtitle && <p className="text-sm text-slate-400 mt-1">{subtitle}</p>}
      </div>
      {action && <div className="flex gap-2">{action}</div>}
    </div>
  );
}
