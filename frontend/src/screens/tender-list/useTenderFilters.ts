import { useSearchParams } from 'react-router';

export type TenderFilterValues = { q: string; category: string; page: number };

/** Bộ lọc nằm trên URL để tải lại hoặc bấm quay về vẫn giữ nguyên. */
export function useTenderFilters() {
  const [params, setParams] = useSearchParams();
  const filters: TenderFilterValues = {
    q: params.get('q') ?? '',
    category: params.get('category') ?? '',
    page: Math.max(1, Number(params.get('page')) || 1),
  };

  /** Đổi từ khóa hay lĩnh vực thì quay về trang 1. */
  function update(next: Partial<TenderFilterValues>) {
    const merged = { ...filters, page: 1, ...next };
    setParams(
      Object.entries(merged)
        .filter(([key, value]) => value && !(key === 'page' && value === 1))
        .map(([key, value]): [string, string] => [key, String(value)]),
    );
  }

  return { filters, update, clear: () => setParams({}) };
}
