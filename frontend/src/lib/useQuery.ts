import { useCallback, useEffect, useState } from 'react';

type State<T> = { key: string; data?: T; error?: string };

/**
 * Tải dữ liệu theo key. Đổi key thì hủy lần tải cũ. Giữ data cũ trong lúc tải để màn hình không nhảy.
 * pollWhile trả true thì hỏi lại sau 1 giây.
 */
export function useQuery<T>(
  key: string,
  load: (signal: AbortSignal) => Promise<T>,
  pollWhile?: (data: T) => boolean,
) {
  const [state, setState] = useState<State<T>>({ key: '' });
  const [round, setRound] = useState(0);
  const reload = useCallback(() => setRound((n) => n + 1), []);

  useEffect(() => {
    const abort = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const run = async () => {
      try {
        const data = await load(abort.signal);
        if (abort.signal.aborted) return;
        setState({ key, data });
        if (pollWhile?.(data)) timer = setTimeout(run, 1000);
      } catch (e) {
        if (!abort.signal.aborted) {
          setState({ key, error: e instanceof Error ? e.message : 'Không tải được dữ liệu.' });
        }
      }
    };
    void run();
    return () => {
      abort.abort();
      clearTimeout(timer);
    };
    // load và pollWhile tạo mới mỗi lần render; key đã đại diện cho đầu vào của chúng.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, round]);

  return { data: state.data, error: state.error, loading: state.key !== key, reload };
}
