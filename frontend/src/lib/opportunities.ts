import type { Match } from '@/lib/matching';
import { api, type Extraction, type Tender } from '@/lib/api';
import { bidApi, type Bid } from '@/lib/bids';

/** Một cơ hội: gói thầu, việc công ty đang theo (nếu có) và lần AI trích yêu cầu mới nhất. */
export type Opportunity = { tender: Tender & Partial<Match>; bid?: Bid; run?: Extraction };

/** Backend chưa có API gộp. Một gói hỏi lỗi thì coi như chưa đánh giá, không làm hỏng cả danh sách. */
export const withAssessments = (tenders: readonly Tender[], bids: readonly Bid[], signal: AbortSignal) =>
  Promise.all(
    tenders.map(async (tender): Promise<Opportunity> => {
      const list = await api.extractions(tender.id, signal).catch(() => []);
      return { tender, bid: bids.find((b) => b.tender.id === tender.id), run: list[0] };
    }),
  );

export const companyBids = async (signal: AbortSignal) =>
  (await bidApi.list({ status: '', page: 1, perPage: 100 }, signal)).data;

/** Gói đã lưu là gói đang chờ Manager quyết định tham gia hay không. */
export const awaitingDecision = (bids: readonly Bid[]) =>
  bids.filter((b) => b.status === 'SAVED').sort((a, b) => a.tender.closingAt.localeCompare(b.tender.closingAt));
