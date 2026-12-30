import type { AiRun } from '@/lib/api';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

/** Các lần chạy AI của một gói, mới nhất ở trên. Theo dõi tới khi chạy xong, và bắt đầu lần mới. */
export function useRuns<T extends AiRun>(key: string, load: (signal: AbortSignal) => Promise<T[]>) {
  const { pending, error: startError, run } = useAction();
  const { data, error, reload } = useQuery(key, load, (list) => list[0]?.status === 'PENDING');

  async function start(request: () => Promise<T>) {
    const started = await run(request);
    if (started) reload();
    return started;
  }

  return {
    runs: data ?? [],
    loaded: data !== undefined,
    running: pending || data?.[0]?.status === 'PENDING',
    error: startError || error || '',
    start,
    reload,
  };
}
