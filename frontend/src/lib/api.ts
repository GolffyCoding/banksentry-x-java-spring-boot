"use client";

export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:8080/api/v1";

export const APP_NAME = process.env.NEXT_PUBLIC_APP_NAME || "BANKSENTRY X";

const TOKEN_KEY = "bsx_token";
const USER_KEY = "bsx_user";

export interface AuthUser {
  id: number;
  username: string;
  email?: string;
  displayName?: string;
  role: string;
  tenantId?: number;
  tenantCode?: string;
  tenantName?: string;
}

export function getToken(): string | null {
  if (typeof window === "undefined") return null;
  return window.localStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (typeof window === "undefined") return;
  if (token) window.localStorage.setItem(TOKEN_KEY, token);
  else window.localStorage.removeItem(TOKEN_KEY);
}

export function getUser(): AuthUser | null {
  if (typeof window === "undefined") return null;
  const raw = window.localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try { return JSON.parse(raw) as AuthUser; } catch { return null; }
}

export function setUser(u: AuthUser | null) {
  if (typeof window === "undefined") return;
  if (u) window.localStorage.setItem(USER_KEY, JSON.stringify(u));
  else window.localStorage.removeItem(USER_KEY);
}

export function clearAuth() {
  setToken(null);
  setUser(null);
}

export async function login(username: string, password: string): Promise<{ token: string; user: AuthUser }> {
  const res = await fetch(`${API_BASE_URL}/auth/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  if (!res.ok) {
    const err = await safeJson(res);
    throw new Error(err?.message || "เข้าสะบบไม่สำเร็จ");
  }
  const data = await res.json();
  setToken(data.token);
  setUser(data.user);
  return { token: data.token, user: data.user };
}

async function safeJson(res: Response): Promise<any> {
  try { return await res.json(); } catch { return null; }
}

export async function apiFetch<T = any>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken();
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    ...(init.headers as Record<string, string> || {}),
  };
  if (token) headers["Authorization"] = `Bearer ${token}`;
  const res = await fetch(`${API_BASE_URL}${path}`, { ...init, headers });
  if (res.status === 401) {
    clearAuth();
    if (typeof window !== "undefined" && window.location.pathname !== "/") {
      window.location.href = "/";
    }
    throw new Error("ไม่ได้รับอนุญาต — กรุณาเข้าสู่ระบบใหม่");
  }
  if (!res.ok) {
    const err = await safeJson(res);
    throw new Error(err?.message || `HTTP ${res.status}`);
  }
  if (res.status === 204) return null as T;
  const text = await res.text();
  if (!text) return null as T;
  return JSON.parse(text) as T;
}

export const api = {
  get: <T = any>(p: string) => apiFetch<T>(p),
  post: <T = any>(p: string, body?: any) => apiFetch<T>(p, { method: "POST", body: body == null ? undefined : JSON.stringify(body) }),
  put: <T = any>(p: string, body?: any) => apiFetch<T>(p, { method: "PUT", body: body == null ? undefined : JSON.stringify(body) }),
  patch: <T = any>(p: string, body?: any) => apiFetch<T>(p, { method: "PATCH", body: body == null ? undefined : JSON.stringify(body) }),
  del: <T = any>(p: string) => apiFetch<T>(p, { method: "DELETE" }),
};
