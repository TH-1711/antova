import { request } from '@/lib/api';
import { readScore, type Extract } from '@/lib/scores';

/** API chấm (M2-07). Máy chủ chưa có thì trả lỗi not_found, xem scoreOrNull. */
export const postScore = (extract: Extract, signal?: AbortSignal) =>
  request<unknown>('/score', { method: 'POST', body: extract, signal }).then(readScore);
