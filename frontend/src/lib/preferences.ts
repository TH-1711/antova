import { request, requestData } from '@/lib/api';

/** Điểm cộng hoặc trừ cho một gói theo các lựa chọn trước của công ty. Chỉ đổi thứ hạng, không loại gói. */
export type Preference = { points: number; reasons: string[] };

/** Một điều hệ thống hiểu từ lý do NO GO. quote là phần câu gốc nói lên điều đó. */
export type PreferenceSignal = {
  id: string;
  meaning: string;
  quote: string;
  tenderId: string;
  tenderName: string;
  aiMode: 'MOCK' | 'API';
  createdAt: string;
};

export const preferenceApi = {
  list: (signal: AbortSignal) => requestData<PreferenceSignal[]>('/preference-signals', { signal }),
  remove: (id: string) => request<void>(`/preference-signals/${encodeURIComponent(id)}`, { method: 'DELETE' }),
};

/** Số có dấu: +2, −4, 0. */
export const signed = (points: number) => {
  if (points === 0) return '0';
  return points > 0 ? `+${points}` : `−${-points}`;
};
