import type { ReactNode } from 'react';
import { useBid } from './bidOutlet';
import { Link } from 'react-router';
import { Panel } from '@/components/Panel';
import { RouteSteps, type RouteStep } from '@/components/RouteSteps';
import { Tag } from '@/components/Tag';
import { daysLeft, formatDateTime } from '@/lib/format';
import { HubActivity } from '@/components/HubActivity';
import { TaskTodo } from '@/components/TaskTodo';
import { AGENT_STATES, tasksOf, type Task } from '@/lib/agents';
import { DossierProgress } from '@/components/DossierProgress';
import { stageOf, type Execution } from '@/lib/bidStage';
import { hubLink, stuckOf } from '@/lib/hubs';

const STEPS = [
  { title: 'Chuẩn bị', icon: 'list', stages: ['Chuẩn bị'] },
  { title: 'Soạn hồ sơ', icon: 'pen', stages: ['Soạn hồ sơ'] },
  { title: 'Phê duyệt', icon: 'clipboard', stages: ['Chờ phê duyệt'] },
  { title: 'Nộp hồ sơ', icon: 'upload', stages: ['Chờ nộp'] },
  {
    title: 'Kết quả',
    icon: 'award',
    stages: ['Chờ kết quả', 'Trúng thầu', 'Trượt thầu'],
  },
] as const;

function stepsOf(row: Execution): RouteStep[] {
  const { name } = stageOf(row);
  const current = STEPS.findIndex((s) => (s.stages as readonly string[]).includes(name));
  const finished = row.bid.status === 'WON' || row.bid.status === 'LOST';
  return STEPS.map((s, i) => ({
    title: s.title,
    note: s.title,
    icon: s.icon,
    state: i < current || finished ? 'done' : i === current ? 'current' : 'todo',
  }));
}

function Stat({ label, value, children }: { label: string; value: ReactNode; children: ReactNode }) {
  return (
    <div className="rounded-panel border-line bg-surface grid content-start gap-1 border px-4 py-3">
      <p className="text-muted">{label}</p>
      <div className="text-2xl font-semibold tabular-nums">{value}</div>
      <div className="text-muted text-xs">{children}</div>
    </div>
  );
}

function Stats({ row }: { row: Execution }) {
  const { tender, status } = row.bid;
  const blockers = stuckOf(row);
  return (
    <div className="grid gap-3 sm:grid-cols-3">
      <Stat label="Tiến độ hồ sơ" value={<DossierProgress row={row} />}>
        Tính theo mục AI soạn đã được duyệt
      </Stat>
      <Stat label="Hạn đóng thầu" value={status === 'PREPARING' ? daysLeft(tender.closingAt) : 'Đã nộp'}>
        {formatDateTime(tender.closingAt)}
      </Stat>
      <Stat label="Việc đang kẹt" value={<span className={blockers > 0 ? 'text-danger' : ''}>{blockers}</span>}>
        {blockers > 0 ? 'Task lỗi hoặc đang kẹt ở AI Hub' : 'Không có task nào bị kẹt'}
      </Stat>
    </div>
  );
}

function Agents({ bidId, tasks }: { bidId: string; tasks: Task[] }) {
  return (
    <Panel title="Các mục hồ sơ">
      <ul className="divide-line grid divide-y">
        {tasks.map((t) => (
          <li key={t.kind} className="flex flex-wrap items-center justify-between gap-2 py-2">
            <Link to={hubLink(bidId, { tab: 'docs', doc: t.kind })} className="hover:text-primary font-semibold">
              {t.agent}
              <span className="text-muted block text-xs font-normal">{t.title}</span>
            </Link>
            <Tag tone={AGENT_STATES[t.state].tone}>{AGENT_STATES[t.state].label}</Tag>
          </li>
        ))}
      </ul>
    </Panel>
  );
}

/** Tab Tổng quan: số liệu, vòng đời gói và việc cần xử lý. */
export function OverviewTab() {
  const { row } = useBid();
  const { bid } = row;
  const tasks = tasksOf(row.drafts);
  return (
    <>
      <Stats row={row} />
      <RouteSteps label="Vòng đời gói thầu" steps={stepsOf(row)} />
      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="grid gap-4">
          <TaskTodo bidId={bid.id} tasks={tasks} />
          <Agents bidId={bid.id} tasks={tasks} />
        </div>
        <HubActivity closingAt={bid.tender.closingAt} tasks={tasks} />
      </div>
    </>
  );
}
