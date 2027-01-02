import { ActionLink } from '@/components/ActionLink';
import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import { HUB_STATE, hubLink, hubStateOf, stuckOf, type HubSummary } from '@/lib/hubs';
import { TASK_STATES, type TaskStatus } from '@/lib/tasks';

/** Những trạng thái đáng nhìn ở danh sách. Lỗi và Đang kẹt gộp vào cột Chỗ kẹt. */
const SHOWN: TaskStatus[] = ['NEEDS_ANSWER', 'REVIEW', 'PROPOSED', 'RUNNING', 'QUEUED', 'DONE'];

function Tasks({ row }: { row: HubSummary }) {
  const shown = SHOWN.flatMap((status) => {
    const count = row.tasks[status];
    return count ? [{ status, count }] : [];
  });
  if (shown.length === 0) return <span className="text-muted">Chưa có task</span>;
  return (
    <ul className="flex flex-wrap gap-1.5">
      {shown.map(({ status, count }) => (
        <li key={status}>
          <Tag tone={TASK_STATES[status].tone}>
            {count} {TASK_STATES[status].label.toLowerCase()}
          </Tag>
        </li>
      ))}
    </ul>
  );
}

function columns(admin: boolean): Column<HubSummary>[] {
  return [
    {
      key: 'name',
      header: 'Gói thầu',
      cell: ({ bid }) => (
        <>
          <Link to={hubLink(bid.id)} className="hover:text-primary font-semibold hover:underline">
            {bid.tender.name}
          </Link>
          <span className="text-muted block text-xs">
            {bid.tender.code} · Đóng thầu {formatDateTime(bid.tender.closingAt)}
          </span>
        </>
      ),
    },
    {
      key: 'status',
      align: 'center',
      header: 'Trạng thái',
      cell: (row) => <Tag tone={HUB_STATE[hubStateOf(row)].tone}>{HUB_STATE[hubStateOf(row)].label}</Tag>,
    },
    {
      key: 'team',
      align: 'center',
      header: 'Đội',
      cell: (row) => (row.created ? `${row.agents} agent` : 'Chưa tạo Hub'),
    },
    { key: 'tasks', align: 'center', header: 'Task', cell: (row) => <Tasks row={row} /> },
    {
      key: 'stuck',
      align: 'center',
      header: 'Chỗ kẹt',
      cell: (row) => (stuckOf(row) > 0 ? <Tag tone="danger">{stuckOf(row)} task</Tag> : '—'),
    },
    {
      key: 'open',
      align: 'center',
      header: 'Thao tác',
      cell: ({ bid, created }) =>
        admin && !created && bid.status === 'PREPARING' ? (
          <ActionLink to={`/ai-hub/new?bid=${bid.id}`} icon="network" label={`Tạo Hub: ${bid.tender.name}`}>
            Tạo Hub
          </ActionLink>
        ) : (
          <ActionLink to={hubLink(bid.id)} icon="open" label={`Mở Hub: ${bid.tender.name}`}>
            Mở Hub
          </ActionLink>
        ),
    },
  ];
}

export function HubTable({ rows, admin }: { rows: readonly HubSummary[]; admin: boolean }) {
  return (
    <DataTable caption="Hub của các gói đang tham gia" columns={columns(admin)} rows={rows} rowKey={(r) => r.bid.id} />
  );
}
