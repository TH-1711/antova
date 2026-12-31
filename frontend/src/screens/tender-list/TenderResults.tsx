import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Pagination } from '@/components/Pagination';
import type { Page, Tender } from '@/lib/api';
import { TenderRow } from './TenderRow';

type Props = {
  result: Page<Tender>;
  /** Đang tải bộ lọc mới: giữ danh sách cũ và làm mờ. */
  loading: boolean;
  isFiltered: boolean;
  onPage: (page: number) => void;
  onClear: () => void;
};

export function TenderResults({ result: { data, meta }, loading, isFiltered, onPage, onClear }: Props) {
  if (data.length === 0) {
    return (
      <EmptyState
        title="Không có gói thầu phù hợp"
        action={isFiltered && <Button onClick={onClear}>Xóa bộ lọc</Button>}
      />
    );
  }
  return (
    <div aria-busy={loading} className="aria-busy:opacity-60">
      <ul aria-label="Danh sách gói thầu">
        {data.map((tender) => (
          <TenderRow key={tender.id} tender={tender} />
        ))}
      </ul>
      <Pagination page={meta.page} totalPages={meta.totalPages} onChange={onPage} />
    </div>
  );
}
