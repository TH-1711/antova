import { Button } from '@/components/Button';
import { DataTable } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Pagination } from '@/components/Pagination';
import type { MatchList, MatchView } from '@/lib/matching';
import { columnsFor } from './columns';

type Props = {
  result: MatchList;
  view: MatchView;
  /** Đang tải bộ lọc mới: giữ bảng cũ và làm mờ. */
  loading: boolean;
  isFiltered: boolean;
  onPage: (page: number) => void;
  onClear: () => void;
};

function Empty({ view, isFiltered, onClear }: Pick<Props, 'view' | 'isFiltered' | 'onClear'>) {
  if (isFiltered) {
    return <EmptyState title="Không có gói thầu phù hợp" action={<Button onClick={onClear}>Xóa bộ lọc</Button>} />;
  }
  if (view === 'rejected') return <EmptyState title="Không có gói nào bị loại" />;
  return (
    <EmptyState
      title="Không có gói nào hợp khẩu vị"
      description="Nới lĩnh vực, địa bàn hoặc khoảng giá để thấy thêm gói."
      action={<LinkButton to="/taste-profile">Sửa khẩu vị</LinkButton>}
    />
  );
}

export function TenderResults({ result, view, loading, isFiltered, onPage, onClear }: Props) {
  const { data, meta } = result;
  return (
    <div aria-busy={loading} className="aria-busy:opacity-60">
      {data.length === 0 ? (
        <Empty view={view} isFiltered={isFiltered} onClear={onClear} />
      ) : (
        <>
          <DataTable caption="Danh sách gói thầu" columns={columnsFor(view)} rows={data} rowKey={(t) => t.id} />
          <Pagination page={meta.page} totalPages={meta.totalPages} onChange={onPage} />
        </>
      )}
    </div>
  );
}
