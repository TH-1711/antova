import { Link, useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { bidApi } from '@/lib/bids';
import { riskApi } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';
import { DossierTable } from './DossierTable';

/** Backend trả 400 khi số trang lẻ hoặc lớn hơn mức này. */
const MAX_PAGE = 100_000;

function pageOf(raw: string | null) {
  const page = Number(raw);
  return Number.isInteger(page) && page >= 1 && page <= MAX_PAGE ? page : 1;
}

function Loading() {
  return (
    <p role="status" className="text-muted py-12 text-center">
      Đang tải danh sách hồ sơ…
    </p>
  );
}

/** Không có dòng nào: đang tải trang khác, chưa có hồ sơ, hoặc số trang trên URL vượt quá số trang. */
function NoRows({ total, loading }: { total: number; loading: boolean }) {
  const link = 'text-primary inline-flex min-h-11 items-center font-semibold underline';
  if (loading) return <Loading />;
  if (total > 0) {
    return (
      <EmptyState
        title="Trang này không có hồ sơ"
        description="Số trang trên địa chỉ lớn hơn số trang hiện có."
        action={
          <Link to="/dossiers" className={link}>
            Về trang 1
          </Link>
        }
      />
    );
  }
  return (
    <EmptyState
      title="Chưa có hồ sơ dự thầu nào"
      description="Mở một gói trong Thông tin thầu rồi bấm Thêm vào dự thầu."
      action={
        <Link to="/tenders" className={link}>
          Đến Thông tin thầu
        </Link>
      }
    />
  );
}

export function DossierListScreen() {
  const [params, setParams] = useSearchParams();
  const page = pageOf(params.get('page'));
  const { data, error, loading, reload } = useQuery(`dossiers|${page}`, (signal) =>
    bidApi.list({ status: '', page, perPage: 10 }, signal),
  );
  const setPage = (next: number) => setParams(next > 1 ? { page: String(next) } : {});
  // Đếm lỗi thì bảng vẫn dùng được, cột Risk Radar chỉ còn liên kết.
  const counts = useQuery('loss-case-counts', (signal) => riskApi.lossCaseCounts(signal));
  const similar = counts.data && new Map(counts.data.map((c) => [c.category, c.count]));

  return (
    <>
      <PageHeader title="Hồ sơ dự thầu" description="Gói vừa cập nhật nằm ở trên." />
      <Panel>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && <Loading />}
        {data?.data.length === 0 && <NoRows total={data.meta.total} loading={loading} />}
        {data && data.data.length > 0 && (
          <div aria-busy={loading} className="aria-busy:opacity-60">
            <DossierTable rows={data.data} similar={similar} />
            <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={setPage} />
          </div>
        )}
      </Panel>
    </>
  );
}
