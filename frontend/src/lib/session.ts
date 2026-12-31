import { useSyncExternalStore } from 'react';

export type User = {
  id: string;
  fullName: string;
  email: string;
  companyId: string;
  companyName: string;
};
export type Session = { token: string; user: User };
/** Điều cần báo ở màn đăng nhập: phiên hết hạn, hoặc máy chủ chưa đăng xuất được thiết bị khác. */
export type SessionNotice = 'expired' | 'otherDevicesActive';

const KEY = 'antova.session';
const listeners = new Set<() => void>();
let current = read();
let notice: SessionNotice | null = null;

function read(): Session | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY) ?? 'null') as Session | null;
  } catch {
    return null;
  }
}

function set(next: Session | null, nextNotice: SessionNotice | null = null) {
  current = next;
  notice = nextNotice;
  if (next) sessionStorage.setItem(KEY, JSON.stringify(next));
  else sessionStorage.removeItem(KEY);
  listeners.forEach((notify) => notify());
}

export const getSession = () => current;
export const signIn = (session: Session) => set(session);
export const signOut = () => set(null);

/** Máy chủ từ chối token. Bỏ qua khi token đó không còn là phiên đang dùng, ví dụ vừa đăng nhập lại. */
export function expireSession(token: string) {
  if (current?.token === token) set(null, 'expired');
}

/** Chỉ thoát được trên máy này. Bỏ qua khi phiên đó đã kết thúc, để không đè lời báo hết hạn. */
export function signOutHereOnly(token: string) {
  if (current?.token === token) set(null, 'otherDevicesActive');
}

function subscribe(notify: () => void) {
  listeners.add(notify);
  return () => listeners.delete(notify);
}

export const useSession = () => useSyncExternalStore(subscribe, getSession);

/** Lời cần báo về phiên trước, null khi người dùng đăng xuất bình thường. */
export const useSessionNotice = () => useSyncExternalStore(subscribe, () => notice);
