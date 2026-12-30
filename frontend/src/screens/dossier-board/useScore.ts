import { useState } from 'react';
import type { Requirement } from '@/lib/api';
import { buildRows, conclude } from '@/lib/dossiers';
import { postScore } from '@/lib/scoreApi';
import { buildExtract, guardConclusion, rowsFromScore, scoreOrNull, type Score } from '@/lib/scores';
import { useQuery } from '@/lib/useQuery';

/** score là null khi API chấm chưa có, lúc đó dùng dữ liệu mẫu. */
function gradeOf(requirements: Requirement[], score: Score | null) {
  if (!score) {
    const rows = buildRows(requirements);
    return { rows, conclusion: conclude(rows), sample: true };
  }
  const rows = rowsFromScore(requirements, score);
  return { rows, conclusion: guardConclusion(rows, score.conclusion), sample: false };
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
    needed ? scoreOrNull(extract, (body) => postScore(body, signal)) : Promise.resolve(null),
  );

  // Chưa xác nhận gì thì không có gì để gửi đi.
  if (!needed) return { grade: gradeOf(requirements, null), error: '', reload };
  // Đang tải thì data và error còn là của lần chấm trước, không dùng.
  if (loading || data === undefined) return { grade: null, error: loading ? '' : (error ?? ''), reload };
  return { grade: gradeOf(requirements, data), error: '', reload };
}
