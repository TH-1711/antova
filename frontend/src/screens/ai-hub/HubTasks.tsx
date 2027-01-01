import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { AGENT_ACTIONS, AGENT_STATES, tasksOf, type Task } from '@/lib/agents';

function columns(bid: Bid): Column<Task>[] {
  const docs = (t: Task) => `/ai-hub?bid=${bid.id}&tab=docs&doc=${t.kind}`;
  return [
    {
      key: 'name',
      header: 'Nhiệm vụ',
      cell: (t) => (
        <Link to={docs(t)} className="hover:text-primary font-semibold hover:underline">
          Soạn {t.title}
        </Link>
      ),
    },
    { key: 'agent', header: 'Phụ trách', cell: (t) => t.agent },
    {
      key: 'state',
      header: 'Trạng thái',
      cell: (t) => <Tag tone={AGENT_STATES[t.state].tone}>{AGENT_STATES[t.state].label}</Tag>,
    },
    { key: 'versions', header: 'Phiên bản', cell: (t) => t.runs.filter((d) => d.status === 'DONE').length },
    { key: 'updated', header: 'Chạy gần nhất', cell: (t) => (t.runs[0] ? formatDateTime(t.runs[0].createdAt) : '—') },
    { key: 'due', header: 'Hạn', cell: () => formatDateTime(bid.tender.closingAt) },
    {
      key: 'next',
      header: 'Việc tiếp theo',
      cell: (t) => (
        <Link to={docs(t)} className="text-primary font-semibold whitespace-nowrap hover:underline">
          {AGENT_ACTIONS[t.state]}
        </Link>
      ),
    },
  ];
}

export function HubTasks({ bid, drafts }: { bid: Bid; drafts: Draft[] }) {
  return (
    <Panel title="Soạn hồ sơ dự thầu">
      <DataTable caption="Nhiệm vụ của đội agent" columns={columns(bid)} rows={tasksOf(drafts)} rowKey={(t) => t.kind} />
    </Panel>
  );
}
