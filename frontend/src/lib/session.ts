import { useSyncExternalStore } from 'react';

export type Role = 'ADMIN' | 'LEAD' | 'STAFF';
export type User = {
  id: string;
  fullName: string;
  email: string;
  companyId: string;
  companyName: string;
  role: Role;
};
export type Session = { token: string; user: User };

// Đổi số khi Session thêm trường bắt buộc, để phiên cũ phải đăng nhập lại.
const KEY = 'antova.session.v2';
const listeners = new Set<() => void>();
let current = read();

function read(): Session | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY) ?? 'null') as Session | null;
  } catch {
    return null;
  }
}

function set(next: Session | null) {
  current = next;
  if (next) sessionStorage.setItem(KEY, JSON.stringify(next));
  else sessionStorage.removeItem(KEY);
  listeners.forEach((notify) => notify());
}

export const getSession = () => current;
export const signIn = (session: Session) => set(session);
export const signOut = () => set(null);

export function useSession() {
  return useSyncExternalStore((notify) => {
    listeners.add(notify);
    return () => listeners.delete(notify);
  }, getSession);
}
