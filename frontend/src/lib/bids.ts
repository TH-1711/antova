import { request, requestData, type Page, type Tender } from '@/lib/api';

export type BidStatus = 'SAVED' | 'PREPARING' | 'SUBMITTED' | 'WON' | 'LOST';

export type Bid = {
  id: string;
  tender: Tender;
  status: BidStatus;
  /** Backend quyết định được chuyển tới đâu. */
  nextStatuses: BidStatus[];
  /** Đã nộp thì file và kết quả chấm đã lưu không đổi được. */
  dossierLocked: boolean;
  /** LOCKED: đang có bản khóa hồ sơ. SUBMITTED: khóa do gói đã nộp. */
  lockReason: 'LOCKED' | 'SUBMITTED' | null;
  updatedAt: string;
};

export const BID_STATUS = {
  SAVED: { label: 'Đã lưu', tone: 'neutral' },
  PREPARING: { label: 'Đang soạn', tone: 'info' },
  SUBMITTED: { label: 'Đã nộp', tone: 'warning' },
  WON: { label: 'Trúng thầu', tone: 'success' },
  LOST: { label: 'Trượt thầu', tone: 'danger' },
} as const satisfies Record<BidStatus, { label: string; tone: string }>;

/** Gói đang theo sắp đóng thầu. daysMark là mốc đã nhắc: còn tối đa 1, 3 hoặc 7 ngày. */
export type DeadlineReminder = {
  bidId: string;
  tenderId: string;
  tenderName: string;
  closingAt: string;
  daysMark: number;
};

/** Mở đầu của câu báo hồ sơ đang khóa, theo đúng lý do. */
export function lockedBecause(bid: Bid) {
  return bid.lockReason === 'LOCKED' ? 'Hồ sơ đang được khóa' : 'Hồ sơ đã khóa vì gói đã nộp';
}

export const bidApi = {
  list: (query: { status: string; page: number; perPage: number }, signal: AbortSignal) =>
    request<Page<Bid>>(
      '/bids?' +
        new URLSearchParams({
          status: query.status,
          page: String(query.page),
          perPage: String(query.perPage),
        }).toString(),
      { signal },
    ),
  get: (id: string, signal: AbortSignal) => requestData<Bid>(`/bids/${encodeURIComponent(id)}`, { signal }),
  reminders: (signal: AbortSignal) => requestData<DeadlineReminder[]>('/deadline-reminders', { signal }),
  /** Rỗng khi công ty chưa theo gói này. */
  ofTender: (tenderId: string, signal: AbortSignal) =>
    requestData<Bid[]>(`/tenders/${encodeURIComponent(tenderId)}/bids`, { signal }),
  create: (tenderId: string) =>
    requestData<Bid>(`/tenders/${encodeURIComponent(tenderId)}/bids`, { method: 'POST' }),
  move: (id: string, status: BidStatus) => requestData<Bid>(`/bids/${id}`, { method: 'PATCH', body: { status } }),
  remove: (id: string) => request<void>(`/bids/${id}`, { method: 'DELETE' }),
};
