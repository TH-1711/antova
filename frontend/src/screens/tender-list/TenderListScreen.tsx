import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { TabLinks } from '@/components/TabLinks';
import { matchApi } from '@/lib/matching';
import { useQuery } from '@/lib/useQuery';
import { MatchNotice } from './MatchNotice';
import { TenderFilters } from './TenderFilters';
import { TenderResults } from './TenderResults';
import { useTenderFilters } from './useTenderFilters';

export function TenderListScreen() {
  const { filters, update, clear, linkTo } = useTenderFilters();
  const { q, category, page, view } = filters;
  const { data, error, loading, reload } = useQuery(`${q}|${category}|${page}|${view}`, (signal) =>
    matchApi.list(filters, signal),
  );
  const count = (n?: number) => (n === undefined ? '' : ` (${n})`);

  return (
    <>
      <PageHeader
        title="Thông tin thầu"
        description="Gói hợp khẩu vị xếp theo điểm, cùng điểm thì gói đóng sớm ở trên."
        action={<LinkButton to="/taste-profile">Sửa khẩu vị</LinkButton>}
      />
      {data && <MatchNotice hasProfile={data.hasProfile} />}
      <TabLinks
        label="Nhóm gói thầu"
        tabs={[
          { to: linkTo('matched'), label: `Phù hợp${count(data?.counts.matched)}`, active: view === 'matched' },
          { to: linkTo('rejected'), label: `Bị loại${count(data?.counts.rejected)}`, active: view === 'rejected' },
        ]}
      />
      <Panel>
        <TenderFilters filters={filters} onChange={update} />
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải gói thầu…
          </p>
        )}
        {data && (
          <TenderResults
            result={data}
            view={view}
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
