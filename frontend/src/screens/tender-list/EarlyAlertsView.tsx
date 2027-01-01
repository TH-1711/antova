import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { earlyAlertApi } from '@/lib/earlyAlerts';
import { useQuery } from '@/lib/useQuery';
import { COLUMNS } from './earlyAlertColumns';
import { pageFrom } from './earlyAlertParams';
import { useTasteDialog } from './useTasteDialog';

/** total là số kế hoạch của mọi trang: lớn hơn 0 nghĩa là chỉ trang đang mở bị trống. */
function NoAlerts({ total }: { total: number }) {
  const taste = useTasteDialog();
  if (total > 0) {
    return (
      <EmptyState
        title="Trang này không còn kế hoạch"
        action={<LinkButton to="/tenders?view=early">Về trang đầu</LinkButton>}
      />
    );
  }
  return (
    <EmptyState
      title="Chưa có kế hoạch nào sắp mời thầu"
      description="Kế hoạch hiện ở đây khi khớp khẩu vị, dự kiến mời thầu từ tháng này trở đi và chưa có thông báo mời thầu."
      action={<LinkButton to={taste.to}>Sửa khẩu vị</LinkButton>}
    />
  );
}

function Alerts({ version }: { version: number }) {
  const [params, setParams] = useSearchParams();
  const page = pageFrom(params.get('page'));
  const { data, error, reload } = useQuery(`early-alerts|${page}|${version}`, (signal) =>
    earlyAlertApi.list(page, signal),
  );
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải kế hoạch…
      </p>
    );
  }
  if (data.data.length === 0) return <NoAlerts total={data.meta.total} />;
  return (
    <>
      <p className="text-muted mb-3 tabular-nums">{data.meta.total} kế hoạch</p>
      <DataTable caption="Kế hoạch sắp mời thầu" columns={COLUMNS} rows={data.data} rowKey={(a) => a.id} />
      <Pagination
        page={data.meta.page}
        totalPages={data.meta.totalPages}
        onChange={(next) => setParams({ view: 'early', ...(next > 1 && { page: String(next) }) })}
      />
    </>
  );
}

/** Báo sớm: gói sắp mời thầu theo kế hoạch. version đổi khi khẩu vị vừa được lưu. */
export function EarlyAlertsView({ version }: { version: number }) {
  return (
    <Panel>
      <Alerts version={version} />
    </Panel>
  );
}
