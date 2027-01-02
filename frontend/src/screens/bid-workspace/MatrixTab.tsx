import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { api, latestDone, type Requirement } from '@/lib/api';
import type { CheckRow } from '@/lib/dossiers';
import { useQuery } from '@/lib/useQuery';
import { useScore } from '@/lib/useScore';
import { useBid } from './bidOutlet';

const STATUS = {
  dat: { label: 'Đạt', tone: 'success' },
  khong_dat: { label: 'Không đạt', tone: 'danger' },
  chua_ro: { label: 'Chưa rõ', tone: 'warning' },
} as const;

function Result({ row }: { row: CheckRow }) {
  if (!row.result) return <Tag tone="neutral">Chờ bạn xác nhận</Tag>;
  const { label, tone } = STATUS[row.result.status];
  return <Tag tone={tone}>{label}</Tag>;
}

const COLUMNS: Column<CheckRow>[] = [
  { key: 'name', header: 'Yêu cầu', cell: (r) => <span className="font-semibold">{r.requirement.name}</span> },
  { key: 'result', align: 'center', header: 'Kết quả', cell: (r) => <Result row={r} /> },
  { key: 'reason', header: 'Căn cứ và phần còn thiếu', cell: (r) => r.result?.reason ?? '—' },
  { key: 'page', header: 'Trang HSMT', cell: (r) => r.requirement.page, align: 'count' },
];

function Matrix({ tenderId, requirements }: { tenderId: string; requirements: Requirement[] }) {
  const { grade, error, reload } = useScore(tenderId, requirements);
  if (error) return <Alert action={<Button onClick={reload}>Chấm lại</Button>}>{error}</Alert>;
  if (!grade) return <p role="status">Đang đối chiếu…</p>;
  return <DataTable caption="Ma trận đáp ứng" columns={COLUMNS} rows={grade.rows} rowKey={(r) => r.requirement.id} />;
}

/** Tab Ma trận đáp ứng: từng yêu cầu đã trích so với năng lực công ty. */
export function MatrixTab() {
  const { tender } = useBid().row.bid;
  const { data, error } = useQuery(`matrix|${tender.id}`, (signal) => api.extractions(tender.id, signal));
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải yêu cầu…</p>;
  const done = latestDone(data);
  return (
    <Panel title="Ma trận đáp ứng">
      {done ? (
        <Matrix tenderId={tender.id} requirements={done.requirements} />
      ) : (
        <EmptyState
          title="Chưa trích yêu cầu từ HSMT"
          action={<LinkButton to={`/tenders/${tender.id}/assessment`}>Đánh giá năng lực</LinkButton>}
        />
      )}
    </Panel>
  );
}
