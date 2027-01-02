import { Button } from '@/components/Button';

type Props = { page: number; totalPages: number; onChange: (page: number) => void };

export function Pagination({ page, totalPages, onChange }: Props) {
  if (totalPages <= 1) return null;
  const go = (next: number) => {
    onChange(next);
    window.scrollTo({ top: 0 });
  };
  return (
    <nav aria-label="Phân trang" className="mt-4 flex items-center justify-end gap-3">
      <Button disabled={page <= 1} onClick={() => go(page - 1)}>
        Trước
      </Button>
      <span className="text-muted tabular-nums">
        Trang {page}/{totalPages}
      </span>
      <Button disabled={page >= totalPages} onClick={() => go(page + 1)}>
        Sau
      </Button>
    </nav>
  );
}
