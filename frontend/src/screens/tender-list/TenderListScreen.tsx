import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { api } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { TenderFilters } from './TenderFilters';
import { TenderResults } from './TenderResults';
import { TenderSummary } from './TenderSummary';
import { useTenderFilters } from './useTenderFilters';
import { useTenderSummary } from './useTenderSummary';

export function TenderListScreen() {
  const { filters, update, clear } = useTenderFilters();
  const { q, category, page } = filters;
  const { data, error, loading, reload } = useQuery(`${q}|${category}|${page}`, (signal) =>
    api.tenders(filters, signal),
  );
  const summary = useTenderSummary(q, category);
  const retry = () => {
    reload();
    summary.reload();
  };

  return (
    <>
      <PageHeader title="Thông tin thầu" description="Sắp xếp theo hạn đóng thầu, gói đóng sớm nhất ở trên." />
      {!error && <TenderSummary {...summary} onRetry={summary.reload} />}
      <Panel title="Danh sách gói thầu">
        <TenderFilters filters={filters} onChange={update} />
        {error && <Alert action={<Button onClick={retry}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải gói thầu…
          </p>
        )}
        {data && (
          <TenderResults
            result={data}
            loading={loading}
            isFiltered={Boolean(q || category)}
            onPage={(p) => update({ page: p })}
            onClear={clear}
          />
        )}
      </Panel>
    </>
  );
}
