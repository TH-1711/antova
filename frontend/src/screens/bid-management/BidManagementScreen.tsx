import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { TabLinks } from '@/components/TabLinks';
import { BID_STATUS, bidApi } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';
import { BidTable } from './BidTable';
import { DeadlineReminders } from './DeadlineReminders';
import { useBidFilters } from './useBidFilters';

export function BidManagementScreen() {
  const { status, page, setPage } = useBidFilters();
  const { data, error, loading, reload } = useQuery(`${status}|${page}`, (signal) =>
    bidApi.list({ status, page, perPage: 20 }, signal),
  );
  const tabs = [
    { to: '/bids', label: 'Tất cả', active: !status },
    ...Object.entries(BID_STATUS).map(([value, { label }]) => ({
      to: `/bids?status=${value}`,
      label,
      active: value === status,
    })),
  ];

  return (
    <>
      <PageHeader title="Quản lý dự thầu" description="Gói vừa cập nhật nằm ở trên." />
      <DeadlineReminders />
      <TabLinks label="Lọc theo trạng thái" tabs={tabs} />
      <Panel>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải gói dự thầu…
          </p>
        )}
        {data?.data.length === 0 && (
          <EmptyState
            title={status ? `Không có gói nào ${BID_STATUS[status].label.toLowerCase()}` : 'Chưa có gói nào đang dự thầu'}
            description="Mở một gói trong Thông tin thầu rồi bấm Thêm vào dự thầu."
            action={
              <Link to="/tenders" className="text-primary font-semibold underline">
                Đến Thông tin thầu
              </Link>
            }
          />
        )}
        {data && data.data.length > 0 && (
          <div aria-busy={loading} className="aria-busy:opacity-60">
            <BidTable rows={data.data} onChanged={reload} />
            <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={setPage} />
          </div>
        )}
      </Panel>
    </>
  );
}
