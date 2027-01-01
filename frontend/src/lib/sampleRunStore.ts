// Lần chạy mẫu đang dở, sống ngoài component: rời trang rồi quay lại vẫn thấy, và không chạy chuỗi thứ hai.
// Khóa theo người dùng. Chỉ import type, để Node nạp thẳng file này khi test.
import type { SampleStep } from '@/lib/sampleRun';

/** Có step là đang chạy. */
export type RunState = { step?: SampleStep; error: string };

const IDLE: RunState = { error: '' };
const states = new Map<string, RunState>();
const listeners = new Set<() => void>();

function set(owner: string, state: RunState) {
  states.set(owner, state);
  listeners.forEach((notify) => notify());
}

export const runState = (owner: string) => states.get(owner) ?? IDLE;

export function subscribeRuns(notify: () => void) {
  listeners.add(notify);
  return () => void listeners.delete(notify);
}

/** Trả kết quả của work. Trả undefined khi người này đang có lần chạy khác, hoặc khi lần này lỗi. */
export async function startRun<T>(owner: string, work: (onStep: (step: SampleStep) => void) => Promise<T>) {
  if (runState(owner).step) return undefined;
  set(owner, { step: 'tender', error: '' });
  try {
    const result = await work((step) => set(owner, { step, error: '' }));
    set(owner, IDLE);
    return result;
  } catch (e) {
    set(owner, { error: e instanceof Error ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.' });
    return undefined;
  }
}

/** Phiên đổi giữa chừng thì dừng, để không ghi tiếp bằng token của tài khoản khác. */
export function guardDeps<T extends object>(deps: T, stillOwner: () => boolean): T {
  const guard = (call: (...args: unknown[]) => unknown) => (...args: unknown[]) =>
    stillOwner() ? call(...args) : Promise.reject(new Error('Phiên đăng nhập đã đổi.'));
  return Object.fromEntries(
    Object.entries(deps).map(([name, call]) => [name, guard(call as (...args: unknown[]) => unknown)]),
  ) as T;
}
