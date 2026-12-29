import { useSyncExternalStore } from 'react';

export type User = {
  id: string;
  fullName: string;
  email: string;
  companyId: string;
  companyName: string;
};
export type Session = { token: string; user: User };

const KEY = 'antova.session';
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
