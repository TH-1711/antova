import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { AgentDesk } from './AgentDesk';
import { DeptSide } from './DeptSide';
import { tasksFor, todos } from './deskState';
import { ManagerPanel } from './ManagerPanel';
import { NewTaskForm } from './NewTaskForm';
import { TodoPanel } from './TodoPanel';
import { useOffice } from './useOffice';

/** Phòng làm việc của các agent: bàn của từng phòng, bên phải là việc cần người xử lý. */
export function Office({ bid }: { bid: Bid }) {
  const [params, setParams] = useSearchParams();
  const [adding, setAdding] = useState(false);
  const { data, error, reload } = useOffice(bid.id);
  const dept = params.get('dept');

  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải phòng làm việc…
      </p>
    );
  }

  const linkTo = (departmentId: string, taskId?: string) =>
    hubLink(bid.id, { dept: departmentId, ...(taskId && { task: taskId }) });
  // Phòng đã tắt hay đã ra khỏi đội chỉ còn hiện khi còn task của gói này.
  const desks = data.agents.filter(
    (a) => (a.departmentActive && data.team.includes(a)) || tasksFor(data.tasks, a.departmentId).length > 0,
  );

  return (
    <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_24rem]">
      <div className="grid min-w-0 gap-4">
        {error && <Alert>{error}</Alert>}
        <ManagerPanel bidId={bid.id} tasks={data.tasks} onChanged={reload} onNewTask={() => setAdding(true)} />
        {adding && (
          <NewTaskForm
            bidId={bid.id}
            agents={data.team}
            onClose={() => setAdding(false)}
            onCreated={(task) => {
              setAdding(false);
              reload();
              setParams({ dept: task.departmentId, task: task.id });
            }}
          />
        )}
        <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {desks.map((agent) => (
            <AgentDesk
              key={agent.departmentId}
              agent={agent}
              tasks={tasksFor(data.tasks, agent.departmentId)}
              to={linkTo(agent.departmentId)}
              selected={dept === agent.departmentId}
            />
          ))}
        </ul>
      </div>
      {/* Màn hẹp thì việc cần xử lý và task đang mở đứng trên các bàn. */}
      <div className="order-first grid min-w-0 gap-4 xl:order-none">
        <TodoPanel todos={todos(data.tasks)} agents={data.agents} linkTo={linkTo} />
        {dept && (
          <DeptSide
            agents={data.agents}
            tasks={data.tasks}
            dept={dept}
            taskId={params.get('task')}
            linkTo={linkTo}
            onChanged={reload}
          />
        )}
      </div>
    </div>
  );
}
