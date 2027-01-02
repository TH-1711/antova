import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { capabilityApi, type Capability } from '@/lib/capabilities';
import { daysUntil } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { KINDS, type KindInfo } from './kinds';

/** Giống ngưỡng nhắc của bảng hạn giấy tờ. */
const EXPIRING_DAYS = 60;

type Row = { kind: KindInfo; items: Capability[] };

const attention = (items: Capability[]) =>
  items.filter((i) => i.expiresOn !== null && daysUntil(i.expiresOn) <= EXPIRING_DAYS).length;

const COLUMNS: Column<Row>[] = [
  {
    key: 'name',
    header: 'Nhóm',
    cell: ({ kind }) => (
      <Link to={`/company?kind=${kind.value}`} className="hover:text-primary font-semibold hover:underline">
        {kind.label}
      </Link>
    ),
  },
  { key: 'count', header: 'Số bản ghi', cell: ({ items }) => items.length, align: 'count' },
  {
    key: 'attention',
    header: 'Cần chú ý',
    cell: ({ items }) => (
      <span className={attention(items) > 0 ? 'text-warning font-bold' : ''}>{attention(items)}</span>
    ),
    align: 'count',
  },
];

const load = (signal: AbortSignal): Promise<Row[]> =>
  Promise.all(KINDS.map(async (kind) => ({ kind, items: await capabilityApi.list(kind.value, signal) })));

/** Bảng các nhóm năng lực, bấm vào tên nhóm để xem và sửa. */
export function GroupOverview() {
  const { data, error } = useQuery('capability-groups', load);
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải các nhóm năng lực…</p>;
  return (
    <Panel>
      <DataTable caption="Các nhóm năng lực" columns={COLUMNS} rows={data} rowKey={(r) => r.kind.value} />
    </Panel>
  );
}
