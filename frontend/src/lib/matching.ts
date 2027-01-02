/**
 * Khớp gói thầu với khẩu vị công ty. Khẩu vị, lọc cứng, lý do loại và NO GO lấy từ máy chủ.
 * Phần còn giả lập của module 1 nằm trong file này: điểm mẫu.
 * Khi có API thật thì thay thân các hàm trong matchApi, giữ nguyên chữ ký.
 */
import { request, requestData, type Page, type Tender } from '@/lib/api';
import { decisionApi, type Decision } from '@/lib/decisions';
import type { Preference } from '@/lib/preferences';

/** Danh sách rỗng hay giá null nghĩa là không giới hạn tiêu chí đó. */
export type TasteProfile = {
  categories: string[];
  provinces: string[];
  minPrice: number | null;
  maxPrice: number | null;
};

/**
 * score đã gồm điểm cộng trừ trong preference, null khi công ty chưa khai khẩu vị.
 * reasons rỗng nghĩa là gói không bị loại. Gói bị loại không có preference.
 */
export type Match = { score: number | null; reasons: string[]; preference?: Preference };
export type MatchedTender = Tender & Match;
export type MatchView = 'matched' | 'rejected';
export type MatchQuery = { q: string; category: string; page: number; view: MatchView };
export type MatchList = Page<MatchedTender> & { counts: Record<MatchView, number>; hasProfile: boolean };

type RejectReason = { code: string; message: string };
type AcceptedTender = Tender & { preference: Preference };
type RejectedTender = Tender & { reasons: RejectReason[] };

const PER_PAGE = 20;
/** Đồng nghiệp cùng công ty cũng thấy, nên không nói "bạn đã chọn". */
const noGoReason = ({ reason }: Decision) => (reason ? `Đã chọn NO GO: ${reason}` : 'Đã chọn NO GO');

const isSet = (p: TasteProfile) =>
  p.categories.length > 0 || p.provinces.length > 0 || p.minPrice !== null || p.maxPrice !== null;

export const tasteApi = {
  get: (): Promise<TasteProfile> => requestData<TasteProfile>('/profile'),
  /** Máy chủ trả lỗi từng ô theo vỏ lỗi chung. */
  save: async (profile: TasteProfile): Promise<void> => {
    await request('/profile', { method: 'PUT', body: profile });
  },
};

/** Điểm mẫu: giá càng gần giữa khoảng thì điểm càng cao. Không phải cách chấm thật. */
function sampleScore(price: number, { minPrice, maxPrice }: TasteProfile) {
  if (minPrice === null || maxPrice === null || maxPrice === minPrice) return 80;
  const half = (maxPrice - minPrice) / 2;
  const distance = Math.min(1, Math.abs(price - minPrice - half) / half);
  return Math.round(100 - 30 * distance);
}

/** Điểm hiện ra luôn nằm trong 0 tới 100. Thứ hạng thì so điểm chưa cắt, để gói sát trần vẫn phân được hơn kém. */
const shownScore = (score: number) => Math.min(100, Math.max(0, score));

/** Phải có đủ mọi gói thì mới xếp theo điểm và chuyển gói NO GO sang nhóm bị loại được. */
async function allPages<T>(path: string, q: string, category: string, signal: AbortSignal) {
  const found: T[] = [];
  for (let page = 1, totalPages = 1; page <= totalPages; page++) {
    const query = new URLSearchParams({ q, category, page: String(page), perPage: '100' });
    const result = await request<Page<T>>(`${path}?${query.toString()}`, { signal });
    found.push(...result.data);
    totalPages = result.meta.totalPages;
  }
  return found;
}

/** Cùng thứ tự với máy chủ: hạn đóng thầu rồi tới ID. */
const byClosing = (a: Tender, b: Tender) =>
  Date.parse(a.closingAt) - Date.parse(b.closingAt) || a.id.localeCompare(b.id);

type Loaded = {
  accepted: AcceptedTender[];
  rejected: RejectedTender[];
  profile: TasteProfile;
  noGo: ReadonlyMap<string, Decision>;
};

/** Chia hai nhóm từ hai danh sách của máy chủ, gói đã chọn NO GO luôn thuộc nhóm bị loại. */
function splitRows({ accepted, rejected, profile, noGo }: Loaded) {
  const noGoReasons = (id: string) => {
    const decision = noGo.get(id);
    return decision ? [noGoReason(decision)] : [];
  };
  const hasProfile = isSet(profile);
  // Chưa khai khẩu vị thì mọi gói cùng điểm nền, thứ hạng chỉ theo các lựa chọn trước.
  const rankOf = (t: AcceptedTender) =>
    (hasProfile ? sampleScore(t.estimatedPrice, profile) : 0) + t.preference.points;
  // Sắp xếp ổn định nên gói cùng điểm vẫn giữ thứ tự hạn đóng thầu của máy chủ.
  const matched: MatchedTender[] = accepted
    .filter((t) => !noGo.has(t.id))
    .sort((a, b) => rankOf(b) - rankOf(a))
    .map((t) => ({ ...t, reasons: [], score: hasProfile ? shownScore(rankOf(t)) : null }));
  const declined: MatchedTender[] = accepted
    .filter((t) => noGo.has(t.id))
    .map((t) => ({ ...t, reasons: noGoReasons(t.id), score: null, preference: undefined }));
  const filtered: MatchedTender[] = rejected.map(({ reasons, ...t }) => ({
    ...t,
    reasons: [...noGoReasons(t.id), ...reasons.map((r) => r.message)],
    score: null,
  }));
  return { matched, rejected: [...declined, ...filtered].sort(byClosing) };
}

function pageOf(rows: MatchedTender[], page: number): Page<MatchedTender> {
  const totalPages = Math.ceil(rows.length / PER_PAGE);
  const current = Math.min(page, Math.max(1, totalPages));
  return {
    data: rows.slice((current - 1) * PER_PAGE, current * PER_PAGE),
    meta: { page: current, perPage: PER_PAGE, total: rows.length, totalPages },
  };
}

export const matchApi = {
  list: async ({ q, category, page, view }: MatchQuery, signal: AbortSignal): Promise<MatchList> => {
    const [accepted, filtered, profile, noGo] = await Promise.all([
      allPages<AcceptedTender>('/tenders', q, category, signal),
      allPages<RejectedTender>('/tenders/rejected', q, category, signal),
      requestData<TasteProfile>('/profile', { signal }),
      decisionApi.noGoAll(signal),
    ]);
    const { matched, rejected } = splitRows({ accepted, rejected: filtered, profile, noGo });
    return {
      ...pageOf(view === 'rejected' ? rejected : matched, page),
      counts: { matched: matched.length, rejected: rejected.length },
      hasProfile: isSet(profile),
    };
  },
  /** So một gói với khẩu vị, không tính NO GO vì trang chi tiết hiện quyết định riêng. */
  of: async (tender: Tender): Promise<Match & { hasProfile: boolean }> => {
    const [profile, match] = await Promise.all([
      tasteApi.get(),
      requestData<{ reasons: RejectReason[]; preference: Preference }>(`/tenders/${encodeURIComponent(tender.id)}/match`),
    ]);
    const hasProfile = isSet(profile);
    const reasons = match.reasons.map((r) => r.message);
    const scored = hasProfile && reasons.length === 0;
    const { preference } = match;
    const score = scored ? shownScore(sampleScore(tender.estimatedPrice, profile) + preference.points) : null;
    return { score, reasons, hasProfile, preference };
  },
};
