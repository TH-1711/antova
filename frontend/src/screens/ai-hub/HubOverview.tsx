import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { HubActivity } from '@/components/HubActivity';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { tasksOf } from '@/lib/agents';
import { aiHubApi } from '@/lib/aiHub';
import { progressOf } from '@/lib/bidStage';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { TASK_STATES, type Task } from '@/lib/tasks';
import { useQuery } from '@/lib/useQuery';
import { waitingOn } from './deskState';
import { HubMetrics, type Metric } from './HubMetrics';
import { OverviewTeam } from './OverviewTeam';
import { useOffice } from './useOffice';

function metricsOf(tasks: readonly Task[], approved: { done: number; total: number }): Metric[] {
  const live = tasks.filter((t) => t.status !== 'OBSOLETE');
  const count = (...states: Task['status'][]) => live.filter((t) => states.includes(t.status)).length;
  return [
    { label: 'Công việc xong', value: `${count('DONE')}/${live.length}`, note: 'task', icon: 'check', tone: 'primary' },
    { label: 'Chờ bạn duyệt', value: `${count('REVIEW')}`, note: 'kết quả', icon: 'file', tone: 'primary' },
    {
      label: 'Đã duyệt',
      value: `${approved.done}/${approved.total}`,
      note: 'mục hồ sơ',
      icon: 'check',
      tone: 'success',
    },
    {
      label: 'Yêu cầu bổ sung',
      value: `${count('NEEDS_ANSWER', 'BLOCKED')}`,
      note: 'đang mở',
      icon: 'alert',
      tone: 'warning',
    },
  ];
}

function Mine({ bidId, tasks }: { bidId: string; tasks: readonly Task[] }) {
  return (
    <Panel title="Cần bạn xử lý">
      {tasks.length === 0 && <EmptyState title="Chưa có việc nào chờ bạn" />}
      <ul className="divide-line grid grid-cols-[minmax(0,1fr)] divide-y">
        {tasks.map((t) => (
          <li key={t.id} className="flex items-center justify-between gap-2 py-2">
            <Link
              to={hubLink(bidId, { tab: 'tasks', dept: t.departmentId, task: t.id })}
              className="hover:text-primary min-w-0 truncate font-semibold"
            >
              {t.title}
            </Link>
            <Tag tone={TASK_STATES[t.status].tone}>{TASK_STATES[t.status].label}</Tag>
          </li>
        ))}
      </ul>
    </Panel>
  );
}

export function HubOverview({ bid }: { bid: Bid }) {
  const { data, error } = useOffice(bid.id);
  const drafts = useQuery(`overview-drafts:${bid.id}`, (signal) => aiHubApi.drafts(bid.id, signal));
  if (error && !data) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải Hub…</p>;
  const written = drafts.data ?? [];
  return (
    <>
      <HubMetrics items={metricsOf(data.tasks, progressOf({ bid, drafts: written, stuck: 0 }))} />
      <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-4 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <OverviewTeam bidId={bid.id} team={data.team} tasks={data.tasks} />
        <div className="grid grid-cols-[minmax(0,1fr)] gap-4">
          <Mine bidId={bid.id} tasks={waitingOn(data.tasks)} />
          <HubActivity closingAt={bid.tender.closingAt} tasks={tasksOf(written)} />
        </div>
      </div>
    </>
  );
}
