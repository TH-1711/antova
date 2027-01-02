import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { Tag } from '@/components/Tag';
import { BID_STATUS } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { hubLink, stuckOf, type HubSummary } from '@/lib/hubs';
import { TASK_STATES, type TaskStatus } from '@/lib/tasks';

const ACTION = 'text-primary inline-flex min-h-11 items-center font-semibold whitespace-nowrap hover:underline';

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
      header: 'Trạng thái',
      cell: ({ bid }) => <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>,
    },
    { key: 'team', header: 'Đội', cell: (row) => (row.created ? `${row.agents} agent` : 'Chưa tạo Hub') },
    { key: 'tasks', header: 'Task', cell: (row) => <Tasks row={row} /> },
    {
      key: 'stuck',
      header: 'Chỗ kẹt',
      cell: (row) => (stuckOf(row) > 0 ? <Tag tone="danger">{stuckOf(row)} task</Tag> : '—'),
    },
    {
      key: 'open',
      header: 'Thao tác',
      cell: ({ bid, created }) =>
        admin && !created && bid.status === 'PREPARING' ? (
          <Link to={`/ai-hub/new?bid=${bid.id}`} aria-label={`Tạo Hub: ${bid.tender.name}`} className={ACTION}>
            Tạo Hub
          </Link>
        ) : (
          <Link to={hubLink(bid.id)} aria-label={`Mở Hub: ${bid.tender.name}`} className={ACTION}>
            Mở Hub
          </Link>
        ),
    },
  ];
}

export function HubTable({ rows, admin }: { rows: readonly HubSummary[]; admin: boolean }) {
  return <DataTable caption="Hub của các gói đang tham gia" columns={columns(admin)} rows={rows} rowKey={(r) => r.bid.id} />;
}
