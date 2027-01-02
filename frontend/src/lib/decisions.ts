import { request, requestData, type Page } from '@/lib/api';
import { bidApi, type Bid } from '@/lib/bids';

/** Một dòng trong nhật ký quyết định của công ty. reason null khi người dùng không ghi lý do. */
export type Decision = {
  id: string;
  tenderId: string;
  choice: 'GO' | 'NO_GO' | 'UNDO';
  reason: string | null;
  createdAt: string;
};

const noGoPath = (tenderId: string) => `/tenders/${encodeURIComponent(tenderId)}/no-go`;

/** NO GO và nhật ký. GO nằm ở decideGo. */
export const decisionApi = {
  /** Nhật ký quyết định của gói, mới nhất trước. */
  log: (tenderId: string, signal: AbortSignal) =>
    requestData<Decision[]>(`/tenders/${encodeURIComponent(tenderId)}/decisions`, { signal }),
  /** NO GO đang có hiệu lực của gói, null khi không có. Nhật ký xếp mới nhất trước. */
  noGoOf: async (tenderId: string, signal: AbortSignal): Promise<Decision | null> => {
    const log = await requestData<Decision[]>(`/tenders/${encodeURIComponent(tenderId)}/decisions`, { signal });
    return log[0]?.choice === 'NO_GO' ? log[0] : null;
  },
  /** Mọi gói đang NO GO, gom theo ID gói. */
  noGoAll: async (signal: AbortSignal): Promise<Map<string, Decision>> => {
    const found = new Map<string, Decision>();
    for (let page = 1, totalPages = 1; page <= totalPages; page++) {
      const result = await request<Page<Decision>>(`/no-go-tenders?page=${page}&perPage=100`, { signal });
      for (const decision of result.data) found.set(decision.tenderId, decision);
      totalPages = result.meta.totalPages;
    }
    return found;
  },
  /** Máy chủ bỏ luôn gói khỏi danh sách chờ quyết định. */
  decline: (tenderId: string, reason: string) =>
    requestData<Decision>(noGoPath(tenderId), { method: 'POST', body: { reason } }),
  undo: (tenderId: string) => request<void>(noGoPath(tenderId), { method: 'DELETE' }),
};

/** GO: tham gia thầu. Gói chưa theo thì tạo trước, rồi chuyển sang đang soạn. Máy chủ tự ghi quyết định. */
export async function decideGo(tenderId: string, bid?: Bid) {
  const saved = bid ?? (await bidApi.create(tenderId));
  await bidApi.move(saved.id, 'PREPARING');
  return saved.id;
}
