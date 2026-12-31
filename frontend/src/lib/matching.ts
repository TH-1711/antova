/**
 * Khớp gói thầu với khẩu vị công ty. TOÀN BỘ phần giả lập của module 1 nằm trong file này.
 * Dữ liệu gói thầu lấy từ API thật; khẩu vị, lý do loại, điểm và NO GO được lưu và tính ngay trên trình duyệt.
 * Khi có API thật thì thay thân các hàm trong tasteApi, matchApi và noGoApi, giữ nguyên chữ ký.
 */
import { ApiError, request, type Page, type Tender } from '@/lib/api';
import { formatMoney } from '@/lib/format';
import { getSession } from '@/lib/session';

/** Danh sách rỗng hay giá null nghĩa là không giới hạn tiêu chí đó. */
export type TasteProfile = {
  categories: string[];
  provinces: string[];
  minPrice: number | null;
  maxPrice: number | null;
};

/** score null khi công ty chưa khai khẩu vị. reasons rỗng nghĩa là gói không bị loại. */
export type Match = { score: number | null; reasons: string[] };
export type MatchedTender = Tender & Match;
export type MatchView = 'matched' | 'rejected';
export type MatchQuery = { q: string; category: string; page: number; view: MatchView };
export type MatchList = Page<MatchedTender> & { counts: Record<MatchView, number>; hasProfile: boolean };

const EMPTY: TasteProfile = { categories: [], provinces: [], minPrice: null, maxPrice: null };
const PER_PAGE = 20;

// TODO(M1-03/M1-04): bỏ localStorage khi Spring Boot lưu khẩu vị và quyết định NO GO theo company_id từ token.
const keyFor = (name: string) => `antova.mock.${name}.${getSession()?.user.companyId ?? ''}`;

function load<T>(name: string, fallback: T): T {
  try {
    return (JSON.parse(localStorage.getItem(keyFor(name)) ?? 'null') as T | null) ?? fallback;
  } catch {
    return fallback;
  }
}

const store = (name: string, value: unknown) => localStorage.setItem(keyFor(name), JSON.stringify(value));

const readProfile = () => load<TasteProfile>('taste', EMPTY);

const isSet = (p: TasteProfile) =>
  p.categories.length > 0 || p.provinces.length > 0 || p.minPrice !== null || p.maxPrice !== null;

export const tasteApi = {
  // TODO(M1-03/M1-04): GET /api/v1/profile
  get: (): Promise<TasteProfile> => Promise.resolve(readProfile()),
  // TODO(M1-03/M1-04): PUT /api/v1/profile, máy chủ trả lỗi từng ô theo vỏ lỗi chung.
  save: async (profile: TasteProfile): Promise<void> => {
    const { minPrice, maxPrice } = profile;
    if (minPrice !== null && maxPrice !== null && minPrice > maxPrice) {
      throw new ApiError('validation', 'Khoảng giá chưa hợp lệ.', {
        maxPrice: 'Giá cao nhất phải lớn hơn hoặc bằng giá thấp nhất.',
      });
    }
    store('taste', profile);
  },
};

const noGoIds = () => load<string[]>('nogo', []);

export const noGoApi = {
  // TODO(M1-06): đọc và ghi quyết định NO GO qua API khi backend có.
  has: (tenderId: string): Promise<boolean> => Promise.resolve(noGoIds().includes(tenderId)),
  set: async (tenderId: string, noGo: boolean): Promise<void> => {
    const rest = noGoIds().filter((id) => id !== tenderId);
    store('nogo', noGo ? [...rest, tenderId] : rest);
  },
};

function priceReason(price: number, { minPrice, maxPrice }: TasteProfile) {
  if (minPrice !== null && price < minPrice) return `Giá gói thấp hơn mức ${formatMoney(minPrice)}`;
  if (maxPrice !== null && price > maxPrice) return `Giá gói cao hơn mức ${formatMoney(maxPrice)}`;
  return '';
}

function reasonsFor(t: Tender, p: TasteProfile, noGo: boolean) {
  return [
    noGo ? 'Bạn đã chọn NO GO' : '',
    p.categories.length > 0 && !p.categories.includes(t.category) ? `Lĩnh vực ${t.category} chưa được chọn` : '',
    p.provinces.length > 0 && !p.provinces.includes(t.province) ? `Địa bàn ${t.province} chưa được chọn` : '',
    priceReason(t.estimatedPrice, p),
  ].filter(Boolean);
}

/** Điểm mẫu: giá càng gần giữa khoảng thì điểm càng cao. Không phải cách chấm thật. */
function sampleScore(price: number, { minPrice, maxPrice }: TasteProfile) {
  if (minPrice === null || maxPrice === null || maxPrice === minPrice) return 80;
  const half = (maxPrice - minPrice) / 2;
  const distance = Math.min(1, Math.abs(price - minPrice - half) / half);
  return Math.round(100 - 30 * distance);
}

// TODO(M1-03/M1-04): lý do loại lấy từ GET /api/v1/tenders/rejected, điểm lấy từ API xếp hạng.
function matchOf(tender: Tender, profile: TasteProfile, noGo: boolean): MatchedTender {
  const reasons = reasonsFor(tender, profile, noGo);
  const scored = isSet(profile) && reasons.length === 0;
  return { ...tender, reasons, score: scored ? sampleScore(tender.estimatedPrice, profile) : null };
}

/** Phải có đủ mọi gói thì mới lọc và xếp hạng được ở trình duyệt. */
async function allTenders(q: string, category: string, signal: AbortSignal) {
  const found: Tender[] = [];
  for (let page = 1, totalPages = 1; page <= totalPages; page++) {
    const query = new URLSearchParams({ q, category, page: String(page), perPage: '100' });
    const result = await request<Page<Tender>>(`/tenders?${query.toString()}`, { signal });
    found.push(...result.data);
    totalPages = result.meta.totalPages;
  }
  return found;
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
    const tenders = await allTenders(q, category, signal);
    const profile = readProfile();
    const noGo = noGoIds();
    const rows = tenders.map((t) => matchOf(t, profile, noGo.includes(t.id)));
    // Sắp xếp ổn định nên gói cùng điểm vẫn giữ thứ tự hạn đóng thầu của máy chủ.
    const matched = rows.filter((r) => r.reasons.length === 0).sort((a, b) => (b.score ?? 0) - (a.score ?? 0));
    const rejected = rows.filter((r) => r.reasons.length > 0);
    return {
      ...pageOf(view === 'rejected' ? rejected : matched, page),
      counts: { matched: matched.length, rejected: rejected.length },
      hasProfile: isSet(profile),
    };
  },
  /** So một gói với khẩu vị, không tính NO GO vì trang chi tiết hiện quyết định riêng. */
  of: (tender: Tender): Promise<Match & { hasProfile: boolean }> => {
    const profile = readProfile();
    const { score, reasons } = matchOf(tender, profile, false);
    return Promise.resolve({ score, reasons, hasProfile: isSet(profile) });
  },
};
