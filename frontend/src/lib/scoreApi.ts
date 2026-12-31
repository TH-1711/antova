import { request } from '@/lib/api';
import { readScore, type Extract } from '@/lib/scores';

/** API chấm. Máy chủ chấm theo nội dung trong database, chỉ dùng ID của các yêu cầu gửi lên. */
export const postScore = (extract: Extract, signal?: AbortSignal) =>
  request<unknown>('/score', { method: 'POST', body: extract, signal }).then(readScore);
