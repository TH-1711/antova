import { useSearchParams } from 'react-router';
import type { MatchQuery, MatchView } from '@/lib/matching';

/** Giá trị mặc định thì không ghi lên URL. */
const isDefault = (key: string, value: string | number) =>
  !value || (key === 'page' && value === 1) || (key === 'view' && value === 'matched');

const toSearch = (filters: MatchQuery): [string, string][] =>
  Object.entries(filters)
    .filter(([key, value]) => !isDefault(key, value))
    .map(([key, value]) => [key, String(value)]);

/** Bộ lọc và nhóm đang mở nằm trên URL để tải lại hoặc bấm quay về vẫn giữ nguyên. */
export function useTenderFilters() {
  const [params, setParams] = useSearchParams();
  const filters: MatchQuery = {
    q: params.get('q') ?? '',
    category: params.get('category') ?? '',
    // Tab Báo sớm có trang riêng, danh sách gói không đọc theo.
    page: params.get('view') === 'early' ? 1 : Math.max(1, Number(params.get('page')) || 1),
    view: params.get('view') === 'rejected' ? 'rejected' : 'matched',
  };

  /** Đổi từ khóa hay lĩnh vực thì quay về trang 1. */
  const update = (next: Partial<MatchQuery>) => setParams(toSearch({ ...filters, page: 1, ...next }));

  return {
    filters,
    update,
    clear: () => update({ q: '', category: '' }),
    linkTo: (view: MatchView) => `/tenders?${new URLSearchParams(toSearch({ ...filters, page: 1, view })).toString()}`,
  };
}
