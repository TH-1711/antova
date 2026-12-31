import { useState } from 'react';
import type { Requirement } from '@/lib/api';
import { postScore } from '@/lib/scoreApi';
import { guardConclusion, rowsFromScore, type Score } from '@/lib/scores';
import { useQuery } from '@/lib/useQuery';

/** Chưa xác nhận gì thì không có gì để chấm, mọi dòng đều chờ xác nhận. */
const NOTHING: Score = { dossier_id: '', results: [], conclusion: 'can_bo_sung' };

function gradeOf(requirements: Requirement[], score: Score) {
  const rows = rowsFromScore(requirements, score);
  return { rows, conclusion: guardConclusion(rows, score.conclusion) };
}

/** Kết quả chấm các yêu cầu đã xác nhận. grade là null khi đang chấm hoặc chấm lỗi. */
export function useScore(tenderId: string, requirements: Requirement[]) {
  const confirmed = requirements.filter((r) => r.confirmed);
  const needed = confirmed.length > 0;
  // Đổi key theo lần thử, để bấm Tải lại thì bỏ lỗi cũ và hiện đang chấm.
  const [attempt, setAttempt] = useState(0);
  const reload = () => setAttempt((n) => n + 1);
  // Key mang cả nội dung đã xác nhận, nên sửa hay xác nhận thêm yêu cầu thì chấm lại.
  const key = `score:${attempt}:${tenderId}:${JSON.stringify(confirmed)}`;
  const { data, error, loading } = useQuery(key, (signal) =>
    needed ? postScore(tenderId, signal) : Promise.resolve(NOTHING),
  );

  if (!needed) return { grade: gradeOf(requirements, NOTHING), error: '', reload };
  // Đang tải thì data và error còn là của lần chấm trước, không dùng.
  if (loading || data === undefined) return { grade: null, error: loading ? '' : (error ?? ''), reload };
  return { grade: gradeOf(requirements, data), error: '', reload };
}
