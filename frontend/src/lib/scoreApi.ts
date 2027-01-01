import { request } from '@/lib/api';
import { readScore } from '@/lib/scores';

/** API chấm (M2-07). Máy chủ tự đọc yêu cầu và chỉ số đã xác nhận, nên chỉ cần gửi mã hồ sơ. */
export const postScore = (tenderId: string, signal?: AbortSignal) =>
  request<unknown>('/score', { method: 'POST', body: { dossier_id: tenderId }, signal }).then(readScore);

/** Chấm sơ bộ: gồm cả yêu cầu chưa xác nhận, máy chủ không lưu kết quả. */
export const postPreliminaryScore = (tenderId: string, signal: AbortSignal) =>
  request<unknown>('/score', { method: 'POST', body: { dossier_id: tenderId, preliminary: true }, signal }).then(
    readScore,
  );
