import { api } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { summarize } from './summarize';

const PER_PAGE = 100;
/** Chặn số lần gọi API. Nhiều gói hơn mức này thì cần backend tính sẵn số liệu. */
const MAX_PAGES = 10;

/** API chỉ trả từng trang, nên phải gộp mọi trang khớp bộ lọc thì tổng mới đúng. */
async function loadSummary(q: string, category: string, signal: AbortSignal) {
  const load = (page: number) => api.tenders({ q, category, page, perPage: PER_PAGE }, signal);
  const first = await load(1);
  const more = Math.min(first.meta.totalPages, MAX_PAGES) - 1;
  const rest = await Promise.all(Array.from({ length: more }, (_, i) => load(i + 2)));
  return summarize([first, ...rest].flatMap((p) => p.data), first.meta.total);
}

export function useTenderSummary(q: string, category: string) {
  return useQuery(`${q}|${category}`, (signal) => loadSummary(q, category, signal));
}
