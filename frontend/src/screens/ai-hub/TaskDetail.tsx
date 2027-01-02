import { useEffect, useRef } from 'react';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { formatDate } from '@/lib/format';
import { TASK_STATES, taskApi, type Task } from '@/lib/tasks';
import { useQuery } from '@/lib/useQuery';
import { ItemPicker } from './ItemPicker';
import { RunHistory } from './RunHistory';
import { TaskDecision } from './TaskDecision';
import { TaskResult } from './TaskResult';
import { TaskThread } from './TaskThread';
import { WorkPackageView } from './WorkPackageView';

type Props = {
  taskId: string;
  /** Đổi khi danh sách task đổi, để khung này tải lại theo. */
  version: string;
  nameOf: (departmentId: string | null) => string;
  onChanged: () => void;
};

function Body({ task, nameOf, onChanged }: { task: Task } & Pick<Props, 'nameOf' | 'onChanged'>) {
  const state = TASK_STATES[task.status];
  const meta = [
    `Phòng ${nameOf(task.departmentId)}`,
    task.deadline ? `hạn ${formatDate(task.deadline)}` : 'chưa đặt hạn',
    `${task.assignerDepartmentId ? `phòng ${nameOf(task.assignerDepartmentId)}` : 'Bid Manager'} giao`,
  ];
  return (
    <Panel title={task.title} action={<Tag tone={state.tone}>{state.label}</Tag>}>
      <div className="grid gap-3">
        <p className="text-muted">{meta.join(' · ')}</p>
        <p className="whitespace-pre-wrap wrap-break-word">{task.detail}</p>
        <AiModeTag mode={task.aiMode} />
        {task.outdated && <Tag tone="warning">Cần xem lại: số liệu chung đã đổi</Tag>}
        {task.status === 'FAILED' && task.failureReason && <Alert>{task.failureReason}</Alert>}
        {task.workPackage && <WorkPackageView pack={task.workPackage} />}
        <TaskResult task={task} onChanged={onChanged} />
        <ItemPicker task={task} onChanged={onChanged} />
        <TaskDecision task={task} onChanged={onChanged} />
        <RunHistory key={`${task.id}:${task.status}`} taskId={task.id} />
        <TaskThread task={task} onChanged={onChanged} />
      </div>
    </Panel>
  );
}

/** Chi tiết một task. Mở task nào thì đưa focus tới đó, để bàn phím và màn hẹp thấy ngay. */
export function TaskDetail({ taskId, version, nameOf, onChanged }: Props) {
  const ref = useRef<HTMLDivElement>(null);
  const { data, error, reload } = useQuery(`task:${taskId}:${version}`, (signal) => taskApi.get(taskId, signal));
  const task = data?.id === taskId ? data : undefined;
  const ready = task !== undefined;

  useEffect(() => {
    if (ready) ref.current?.focus();
  }, [taskId, ready]);

  const changed = () => {
    reload();
    onChanged();
  };

  return (
    <div ref={ref} tabIndex={-1} className="grid min-w-0 gap-2">
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!task && !error && (
        <p role="status" className="text-muted py-6 text-center">
          Đang tải task…
        </p>
      )}
      {task && <Body task={task} nameOf={nameOf} onChanged={changed} />}
    </div>
  );
}
