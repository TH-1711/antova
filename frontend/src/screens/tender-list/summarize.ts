import type { Tender } from '@/lib/api';
import { isClosed } from '@/lib/format';

/** Nhóm giá, xét từ trên xuống. */
const PRICE_GROUPS = [
  { key: 'high', label: 'Trên 3 tỷ', min: 3_000_000_001 },
  { key: 'mid', label: '1 đến 3 tỷ', min: 1_000_000_000 },
  { key: 'low', label: 'Dưới 1 tỷ', min: 0 },
] as const;

function byCategory(tenders: readonly Tender[]) {
  const counts = new Map<string, number>();
  for (const t of tenders) counts.set(t.category, (counts.get(t.category) ?? 0) + 1);
  return [...counts].map(([name, count]) => ({ name, count }));
}

function byPrice(tenders: readonly Tender[]) {
  const sums = new Map<string, number>();
  for (const t of tenders) {
    const { key } = PRICE_GROUPS.find((g) => t.estimatedPrice >= g.min) ?? PRICE_GROUPS[2];
    sums.set(key, (sums.get(key) ?? 0) + t.estimatedPrice);
  }
  return PRICE_GROUPS.filter((g) => sums.has(g.key)).map((g) => ({
    key: g.key,
    label: g.label,
    sum: sums.get(g.key) ?? 0,
  }));
}

/**
 * Số liệu đầu màn. tenders xếp theo hạn đóng tăng dần, có thể thiếu các trang cuối khi quá nhiều:
 * khi đó complete là false và không được hiện tổng giá hay cách chia.
 */
export function summarize(tenders: readonly Tender[], total: number, now = Date.now()) {
  return {
    total,
    complete: tenders.length >= total,
    totalPrice: tenders.reduce((sum, t) => sum + t.estimatedPrice, 0),
    categories: byCategory(tenders),
    priceGroups: byPrice(tenders),
    /** Gói còn mở có hạn gần nhất. Không có khi mọi gói đã đóng. */
    next: tenders.find((t) => !isClosed(t.closingAt, now)),
  };
}

export type TenderSummaryData = ReturnType<typeof summarize>;
