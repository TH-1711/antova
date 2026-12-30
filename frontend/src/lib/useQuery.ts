import { useCallback, useEffect, useState } from 'react';

type State<T> = { key: string; data?: T; error?: string };

/**
 * Tải dữ liệu theo key. Đổi key thì hủy lần tải cũ. Giữ data cũ trong lúc tải để màn hình không nhảy.
 * pollWhile trả true thì hỏi lại sau 1 giây. Một nhịp hỏi lại bị lỗi thì giữ data cũ, báo lỗi và hỏi tiếp.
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
    // Đang theo dõi dở mà bấm tải lại thì vẫn tính là đang theo dõi.
    let polling = state.key === key && state.data !== undefined && (pollWhile?.(state.data) ?? false);
    const run = async () => {
      try {
        const data = await load(abort.signal);
        if (abort.signal.aborted) return;
        setState({ key, data });
        polling = pollWhile?.(data) ?? false;
      } catch (e) {
        if (abort.signal.aborted) return;
        const error = e instanceof Error ? e.message : 'Không tải được dữ liệu.';
        setState((last) => (polling ? { key, data: last.data, error } : { key, error }));
      }
      if (polling) timer = setTimeout(run, 1000);
    };
    void run();
    return () => {
      abort.abort();
      clearTimeout(timer);
    };
    // load và pollWhile tạo mới mỗi lần render; key đã đại diện cho đầu vào của chúng. state chỉ đọc lúc bắt đầu.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key, round]);

  return { data: state.data, error: state.error, loading: state.key !== key, reload };
}
