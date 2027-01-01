import { useState } from 'react';
import { api, failureOf, latestDone, type Extraction } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';

const foundIn = (list: Extraction[] = []) => latestDone(list)?.requirements ?? [];
/** Vừa bấm, máy chủ chưa trả lần trích mới thì coi là đang chờ. */
const progressOf = (run?: Extraction) =>
  run?.status === 'PENDING' ? { step: run.step, percent: run.percent } : { step: 'QUEUED' as const, percent: 0 };

/** Lần trích yêu cầu mới nhất của gói thầu: theo dõi tới khi AI chạy xong, và bắt đầu lần mới. */
export function useExtraction(tenderId: string) {
  const [starting, setStarting] = useState(false);
  const [startError, setStartError] = useState('');
  const { data, error, reload } = useQuery(
    tenderId,
    (signal) => api.extractions(tenderId, signal),
    (list) => list[0]?.status === 'PENDING',
  );
  const latest = data?.[0];
  const status = latest?.status;

  async function start() {
    setStarting(true);
    setStartError('');
    try {
      await api.requestExtraction(tenderId);
      reload();
    } catch (e) {
      setStartError(e instanceof Error ? e.message : 'Chưa gửi được yêu cầu. Vui lòng thử lại.');
    } finally {
      setStarting(false);
    }
  }

  const failure = startError || error || (starting ? '' : failureOf(latest));

  return {
    latest,
    loaded: data !== undefined,
    running: starting || status === 'PENDING',
    progress: progressOf(latest),
    failure,
    /** Yêu cầu của lần trích xong mới nhất, còn đó khi lần mới hơn đang chạy hoặc lỗi. */
    found: foundIn(data),
    start,
  };
}
