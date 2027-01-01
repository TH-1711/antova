import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { earlyAlertApi, type EarlyAlert } from '@/lib/earlyAlerts';
import { formatMoney } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';

/** yyyy-mm-dd thành "Tháng m/yyyy", không đổi qua múi giờ. */
function monthOf(date: string) {
  const [year, month] = date.split('-');
  return `Tháng ${Number(month)}/${year}`;
}

const COLUMNS: Column<EarlyAlert>[] = [
  {
    key: 'name',
    header: 'Kế hoạch',
    cell: (a) => (
      <>
        <span className="font-semibold">{a.name}</span>
        <span className="text-muted block text-xs">
          {a.planCode} · {a.investor}
        </span>
        <span className="text-muted block text-xs">
          {a.category} · {a.province}
        </span>
        {a.sample && <Tag tone="warning">Dữ liệu mẫu</Tag>}
      </>
    ),
  },
  { key: 'month', header: 'Dự kiến mời thầu', cell: (a) => monthOf(a.expectedMonth) },
  { key: 'price', header: 'Giá dự kiến', align: 'right', cell: (a) => formatMoney(a.estimatedPrice) },
  {
    key: 'prepare',
    header: 'Nên chuẩn bị',
    cell: (a) =>
      a.preparations.length === 0 ? (
        <span className="text-muted">Chưa có gợi ý cho lĩnh vực này</span>
      ) : (
        <ul className="list-disc pl-4 text-sm">
          {a.preparations.map((p) => (
            <li key={p.task}>{p.task}</li>
          ))}
        </ul>
      ),
  },
];

function Alerts() {
  const [params, setParams] = useSearchParams();
  const page = Math.max(1, Number(params.get('page')) || 1);
  const { data, error, reload } = useQuery(`early-alerts|${page}`, (signal) => earlyAlertApi.list(page, signal));
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải kế hoạch…
      </p>
    );
  }
  if (data.data.length === 0) {
    return (
      <EmptyState
        title="Chưa có kế hoạch nào sắp mời thầu"
        action={<LinkButton to="/taste-profile">Sửa khẩu vị</LinkButton>}
      />
    );
  }
  return (
    <>
      <DataTable caption="Kế hoạch sắp mời thầu" columns={COLUMNS} rows={data.data} rowKey={(a) => a.id} />
      <Pagination
        page={data.meta.page}
        totalPages={data.meta.totalPages}
        onChange={(next) => setParams(next > 1 ? { page: String(next) } : {})}
      />
    </>
  );
}

export function EarlyAlertScreen() {
  return (
    <>
      <PageHeader title="Báo sớm" description="Gói sắp mời thầu theo kế hoạch, hợp khẩu vị công ty." />
      <Panel>
        <Alerts />
      </Panel>
    </>
  );
}
