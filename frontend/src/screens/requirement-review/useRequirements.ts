import { useState } from 'react';
import { api, latestDone, type Requirement } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';

/** Yêu cầu của lần trích xong mới nhất, có ghép những bản vừa xác nhận hoặc sửa. */
export function useRequirements(tenderId: string) {
  const { data, error, reload } = useQuery(
    tenderId,
    (signal) => api.extractions(tenderId, signal),
    // Đang trích lại thì hỏi tiếp, để bản mới tự hiện và các nút mở lại.
    (list) => list[0]?.status === 'PENDING',
  );
  const [saved, setSaved] = useState<Record<string, Requirement>>({});
  const latest = latestDone(data ?? []);

  return {
    loaded: data !== undefined,
    error,
    reload,
    newest: data?.[0],
    redoing: data?.[0]?.status === 'PENDING',
    aiMode: latest?.aiMode ?? null,
    requirements: (latest?.requirements ?? []).map((r) => saved[r.id] ?? r),
    apply: (next: Requirement) => setSaved((all) => ({ ...all, [next.id]: next })),
  };
}
