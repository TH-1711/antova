import { Link } from 'react-router';
import { Icon, type IconName } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { HubWorkload } from './AgentWorkload';
import { TaskTodo as Todo } from '@/components/TaskTodo';
import { HubActivity } from '@/components/HubActivity';
import { tasksOf, type Task } from '@/lib/agents';

const COUNTS = [
  { label: 'Đã phê duyệt', states: ['APPROVED'], color: 'text-success' },
  { label: 'Chờ phê duyệt', states: ['WAITING'], color: 'text-warning' },
  { label: 'Cần xử lý lại', states: ['REJECTED', 'FAILED'], color: 'text-danger' },
  { label: 'Chưa xong', states: ['MISSING', 'PENDING'], color: 'text-ink' },
];

function Counts({ bidId, tasks }: { bidId: string; tasks: Task[] }) {
  return (
    <ul className="grid grid-cols-2 gap-3 lg:grid-cols-4">
      {COUNTS.map((c) => (
        <li key={c.label}>
          <Link
            to={`/ai-hub?bid=${bidId}&tab=tasks`}
            className="rounded-panel border-line bg-surface hover:border-primary flex items-center gap-3 border px-4 py-2"
          >
            <span className={`text-2xl font-semibold tabular-nums ${c.color}`}>
              {tasks.filter((t) => c.states.includes(t.state)).length}
            </span>
            <span className="text-muted flex-1">{c.label}</span>
            <Icon name="next" />
          </Link>
        </li>
      ))}
    </ul>
  );
}

function Resources({ bid }: { bid: Bid }) {
  const tender = `/tenders/${bid.tender.id}`;
  const links: { to: string; icon: IconName; label: string }[] = [
    { to: `${tender}/requirements`, icon: 'list', label: 'Yêu cầu HSMT' },
    { to: `${tender}/dossier`, icon: 'clipboard', label: 'Bảng đối chiếu hồ sơ' },
    { to: `/risk-radar?bid=${bid.id}`, icon: 'radar', label: 'Rủi ro từ hồ sơ cũ' },
    { to: `/tovabot?bid=${bid.id}`, icon: 'bot', label: 'Hỏi TovaBot về gói này' },
  ];
  return (
    <Panel title="Tài liệu và công cụ của gói">
      <ul className="grid gap-2 sm:grid-cols-2">
        {links.map((l) => (
          <li key={l.to}>
            <Link to={l.to} className="border-line rounded-control hover:border-primary flex items-center gap-2 border p-3 font-semibold">
              <Icon name={l.icon} />
              {l.label}
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  );
}

export function HubOverview({ bid, drafts }: { bid: Bid; drafts: Draft[] }) {
  const tasks = tasksOf(drafts);
  return (
    <>
      <Counts bidId={bid.id} tasks={tasks} />
      <HubWorkload bid={bid} drafts={drafts} />
      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="grid gap-4">
          <Todo bidId={bid.id} tasks={tasks} />
          <Resources bid={bid} />
        </div>
        <HubActivity closingAt={bid.tender.closingAt} tasks={tasks} />
      </div>
    </>
  );
}
