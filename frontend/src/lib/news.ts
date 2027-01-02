import { requestData, type AiRun } from '@/lib/api';

export type NewsLabel = 'LATE_PAYMENT' | 'CANCELLED' | 'SCHEDULE_CHANGE' | 'COMPLAINT' | 'AWARD' | 'OTHER';

export type NewsItem = {
  title: string;
  /** Luôn là bài trên baodauthau.vn, dịch vụ AI đã lọc. */
  url: string;
  publishedAt: string;
  /** INVESTOR: bài có tên chủ đầu tư. PROVINCE: bài chỉ nhắc cùng tỉnh. */
  mention: 'INVESTOR' | 'PROVINCE';
  /** label và quote là null khi câu trích AI đưa ra không có trong bài. */
  label: NewsLabel | null;
  quote: string | null;
};

export type InvestorNews = {
  aiMode: AiRun['aiMode'];
  investor: string;
  province: string;
  items: NewsItem[];
  /** Số bài đã đọc và khoảng ngày của chúng. */
  scanned: number;
  since: string | null;
  until: string | null;
};

export const newsApi = {
  find: (bidId: string) => requestData<InvestorNews>(`/bids/${bidId}/investor-news`, { method: 'POST' }),
};
