import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { TASK_STATES } from '@/lib/tasks';
import { useOffice } from './useOffice';

/** Tab Nhật ký: các task theo thời điểm giao, mới nhất trước. */
export function HubLog({ bid }: { bid: Bid }) {
  const { data, error } = useOffice(bid.id);
  if (error && !data) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải nhật ký…</p>;
  const names = new Map(data.agents.map((a) => [a.departmentId, a.name]));
  const tasks = [...data.tasks].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  return (
    <Panel title="Nhật ký hoạt động">
      {tasks.length === 0 && <EmptyState title="Chưa có hoạt động nào" />}
      <ol className="divide-line grid divide-y">
        {tasks.map((t) => (
          <li key={t.id} className="flex flex-wrap justify-between gap-2 py-2">
            <div className="grid min-w-0">
              <span className="font-semibold wrap-break-word">{t.title}</span>
              <span className="text-muted">
                Giao cho {names.get(t.departmentId) ?? 'phòng đã rời đội'} lúc {formatDateTime(t.createdAt)}
              </span>
            </div>
            <Tag tone={TASK_STATES[t.status].tone}>{TASK_STATES[t.status].label}</Tag>
          </li>
        ))}
      </ol>
    </Panel>
  );
}
