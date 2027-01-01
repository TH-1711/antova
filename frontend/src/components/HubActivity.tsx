import { Icon } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { formatDateTime } from '@/lib/format';
import type { Task } from '@/lib/agents';

const EVENTS = {
  DONE: { verb: 'tạo bản nháp', icon: 'file', color: 'text-success' },
  PENDING: { verb: 'đang soạn', icon: 'clock', color: 'text-primary' },
  FAILED: { verb: 'soạn lỗi', icon: 'alert', color: 'text-danger' },
} as const;

/** Nhật ký lấy từ các lần chạy AI thật của gói, mới nhất ở trên. */
export function HubActivity({ closingAt, tasks }: { closingAt: string; tasks: Task[] }) {
  const events = tasks
    .flatMap((t) => t.runs.map((run) => ({ ...run, agent: t.agent, title: t.title })))
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  return (
    <Panel title="Hoạt động">
      <ol className="border-line grid gap-3 border-l pl-4">
        <li>
          <p className="font-semibold">Hạn đóng thầu</p>
          <p className="text-muted text-xs">{formatDateTime(closingAt)}</p>
        </li>
        {events.map((e) => (
          <li key={e.id} className="flex gap-2">
            <span className={EVENTS[e.status].color}>
              <Icon name={EVENTS[e.status].icon} />
            </span>
            <div className="min-w-0">
              <p>
                <span className="font-semibold">{e.agent}</span> {EVENTS[e.status].verb} {e.title}
              </p>
              <p className="text-muted text-xs">{formatDateTime(e.createdAt)}</p>
            </div>
          </li>
        ))}
        {events.length === 0 && <li className="text-muted">Chưa có mục nào được đưa vào hồ sơ.</li>}
      </ol>
    </Panel>
  );
}
