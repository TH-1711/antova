import { useState } from 'react';
import type { Requirement } from '@/lib/api';
import { conclude, type CheckRow } from '@/lib/dossiers';
import { postScore } from '@/lib/scoreApi';
import { buildExtract, guardConclusion, rowsFromScore, type Score } from '@/lib/scores';
import { useQuery } from '@/lib/useQuery';

function gradeOf(requirements: Requirement[], score: Score) {
  const rows = rowsFromScore(requirements, score);
  return { rows, conclusion: guardConclusion(rows, score.conclusion) };
}

/** Chưa xác nhận yêu cầu nào: mọi dòng đều chờ, không có kết quả. */
function waitingGrade(requirements: Requirement[]) {
  const rows: CheckRow[] = requirements.map((requirement) => ({ requirement, result: null }));
  return { rows, conclusion: conclude(rows) };
}

/** Kết quả chấm các yêu cầu đã xác nhận. grade là null khi đang chấm hoặc chấm lỗi. */
export function useScore(tenderId: string, requirements: Requirement[]) {
  const extract = buildExtract(tenderId, requirements);
  const needed = extract.requirements.length > 0;
  // Đổi key theo lần thử, để bấm Tải lại thì bỏ lỗi cũ và hiện đang chấm.
  const [attempt, setAttempt] = useState(0);
  const reload = () => setAttempt((n) => n + 1);
  // Key mang cả nội dung gửi đi, nên sửa hay xác nhận thêm yêu cầu thì chấm lại.
  const { data, error, loading } = useQuery(`score:${attempt}:${JSON.stringify(extract)}`, (signal) =>
    needed ? postScore(extract, signal) : Promise.resolve(null),
  );

  // Chưa xác nhận gì thì không có gì để gửi đi.
  if (!needed) return { grade: waitingGrade(requirements), error: '', reload };
  // Đang tải thì data và error còn là của lần chấm trước, không dùng.
  if (loading || !data) return { grade: null, error: loading ? '' : (error ?? ''), reload };
  return { grade: gradeOf(requirements, data), error: '', reload };
}
