import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { LinkButton } from '@/components/LinkButton';
import { matchApi, type MatchQuery, type MatchView } from '@/lib/matching';
import { awaitingDecision, companyBids, withAssessments } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { OpportunityTable } from './OpportunityTable';
import { TenderFilters } from './TenderFilters';
import { useTasteDialog } from './useTasteDialog';
import type { useTenderFilters } from './useTenderFilters';

const Loading = () => (
  <p role="status" className="text-muted py-12 text-center">
    Đang tải gói thầu…
  </p>
);

/** Gói đã lọc theo khẩu vị kèm trạng thái đánh giá và quyết định của công ty. */
export function useMarket(filters: MatchQuery, version: number) {
  const { q, category, page, view } = filters;
  return useQuery(`market|${q}|${category}|${page}|${view}|${version}`, async (signal) => {
    const [result, bids] = await Promise.all([matchApi.list(filters, signal), companyBids(signal)]);
    return { ...result, rows: await withAssessments(result.data, bids, signal) };
  });
}

type EmptyProps = { view: MatchView; isFiltered: boolean; onClear: () => void };

function NoTenders({ view, isFiltered, onClear }: EmptyProps) {
  const taste = useTasteDialog();
  if (isFiltered) {
    return <EmptyState title="Không có gói thầu phù hợp" action={<Button onClick={onClear}>Xóa bộ lọc</Button>} />;
  }
  if (view === 'rejected') return <EmptyState title="Không có gói nào bị loại" />;
  return (
    <EmptyState
      title="Không có gói nào hợp khẩu vị"
      description="Nới lĩnh vực, địa bàn hoặc khoảng giá để thấy thêm gói."
      action={<LinkButton to={taste.to}>Sửa khẩu vị</LinkButton>}
    />
  );
}

type DiscoveryProps = ReturnType<typeof useTenderFilters> & {
  market: ReturnType<typeof useMarket>;
  onChanged: () => void;
  tasteTo: string;
};

/** Gói hợp khẩu vị hoặc gói bị loại, có lọc và phân trang. */
export function DiscoveryView({ filters, update, clear, market, onChanged, tasteTo }: DiscoveryProps) {
  const { q, category, view } = filters;
  const { data, error, loading, reload } = market;
  return (
    <Panel>
      <TenderFilters filters={filters} onChange={update} tasteTo={tasteTo} />
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <Loading />}
      {data && data.rows.length === 0 && <NoTenders view={view} isFiltered={Boolean(q || category)} onClear={clear} />}
      {data && data.rows.length > 0 && (
        <div aria-busy={loading} className="aria-busy:opacity-60">
          <OpportunityTable rows={data.rows} view={view} onChanged={onChanged} />
          <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={(p) => update({ page: p })} />
        </div>
      )}
    </Panel>
  );
}

/** Chờ quyết định: các gói đã lưu, Manager chọn tham gia hay không. */
export function DecisionView({ onChanged }: { onChanged: () => void }) {
  const { data, error, reload } = useQuery('decide', async (signal) => {
    const bids = awaitingDecision(await companyBids(signal));
    const tenders = bids.map((b) => b.tender);
    return withAssessments(tenders, bids, signal);
  });
  const changed = () => {
    reload();
    onChanged();
  };
  return (
    <Panel>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <Loading />}
      {data && data.length === 0 && (
        <EmptyState
          title="Không có gói nào chờ quyết định"
          description="Bấm ngôi sao ở một gói để đưa vào danh sách này."
        />
      )}
      {data && data.length > 0 && <OpportunityTable rows={data} onChanged={changed} />}
    </Panel>
  );
}
