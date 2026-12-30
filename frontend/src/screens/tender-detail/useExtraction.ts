import { useState } from 'react';
import { api } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';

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

  const failure =
    startError ||
    error ||
    (status === 'FAILED' && !starting
      ? (latest?.failureReason ?? 'AI chưa trích được yêu cầu. Kiểm tra dịch vụ AI rồi chạy lại.')
      : '');

  return { latest, loaded: data !== undefined, running: starting || status === 'PENDING', failure, start };
}
