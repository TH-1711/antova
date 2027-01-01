import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { DeadlineTag } from '@/components/DeadlineTag';
import { Icon } from '@/components/Icon';
import { Tag } from '@/components/Tag';
import { BID_STATUS } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { AGENT_STATES, HUB_STATES, SECTIONS, agentState, hubState } from '@/lib/agents';
import type { Hub } from './useHubs';

const DOTS = {
  neutral: 'bg-canvas border-line text-muted',
  info: 'bg-wash border-primary text-primary',
  success: 'bg-success border-success text-surface',
  warning: 'bg-warning/10 border-warning text-warning',
  danger: 'bg-danger/10 border-danger text-danger',
};

function HubName({ hub: { bid } }: { hub: Hub }) {
  return (
    <div className="flex items-start gap-3">
      <span className="bg-wash text-primary rounded-control grid size-9 shrink-0 place-items-center">
        <Icon name="folder" />
      </span>
      <div className="min-w-0">
        <Link to={`/ai-hub?bid=${bid.id}`} className="text-ink hover:text-primary font-semibold hover:underline">
          {bid.tender.name}
        </Link>
        <p className="text-muted text-xs">
          {bid.tender.code} · {bid.tender.investor}
        </p>
      </div>
    </div>
  );
}

/** Mỗi chấm là một agent. Rê chuột để xem agent nào đang ở bước nào. */
function Milestones({ hub: { drafts } }: { hub: Hub }) {
  const states = SECTIONS.map((s) => ({ ...s, key: agentState(drafts, s.kind) }));
  const approved = states.filter((s) => s.key === 'APPROVED').length;
  return (
    <div className="flex items-center gap-3">
      <ul className="flex gap-1.5">
        {states.map((s) => {
          const { tone, label, icon } = AGENT_STATES[s.key];
          return (
            <li
              key={s.kind}
              title={`${s.agent}: ${label}`}
              className={`grid size-7 place-items-center rounded-full border [&>svg]:size-4 ${DOTS[tone]}`}
            >
              <Icon name={s.key === 'MISSING' ? s.icon : icon} />
              <span className="sr-only">
                {s.agent}: {label}
              </span>
            </li>
          );
        })}
      </ul>
      <span className="text-muted text-xs whitespace-nowrap tabular-nums">
        {approved}/{states.length} đã duyệt
      </span>
    </div>
  );
}

function StateTag({ hub }: { hub: Hub }) {
  const { tone, label } = HUB_STATES[hubState(hub.drafts)];
  return <Tag tone={tone}>{label}</Tag>;
}

function NextAction({ hub: { bid, drafts } }: { hub: Hub }) {
  return (
    <Link to={`/ai-hub?bid=${bid.id}`} className="text-primary font-semibold whitespace-nowrap hover:underline">
      {HUB_STATES[hubState(drafts)].action}
      <span className="sr-only">, {bid.tender.name}</span>
    </Link>
  );
}

const COLUMNS: readonly Column<Hub>[] = [
  { key: 'name', header: 'AI Hub', cell: (hub) => <HubName hub={hub} /> },
  { key: 'state', header: 'Trạng thái', cell: (hub) => <StateTag hub={hub} /> },
  { key: 'agents', header: 'Đội agent', cell: (hub) => <Milestones hub={hub} /> },
  {
    key: 'closing',
    header: 'Đóng thầu',
    cell: ({ bid }) => (
      <div className="grid justify-items-start gap-1">
        <span className="whitespace-nowrap tabular-nums">{formatDateTime(bid.tender.closingAt)}</span>
        <DeadlineTag closingAt={bid.tender.closingAt} />
      </div>
    ),
  },
  {
    key: 'bid',
    header: 'Dự thầu',
    cell: ({ bid }) => <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>,
  },
  { key: 'next', header: 'Việc tiếp theo', cell: (hub) => <NextAction hub={hub} /> },
];

export function HubTable({ rows }: { rows: Hub[] }) {
  return <DataTable caption="Danh mục AI Hub" columns={COLUMNS} rows={rows} rowKey={(hub) => hub.bid.id} />;
}
