import { Link } from 'react-router';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { AGENT_ACTIONS, AGENT_STATES, type Task } from '@/lib/agents';
import { hubLink } from '@/lib/hubs';

/** Lý do một mục đang chờ người, lấy từ ghi chú duyệt hoặc lỗi của lần chạy. */
function reasonOf({ state, runs }: Task) {
  if (state === 'FAILED') return runs[0]?.failureReason ?? 'AI chưa soạn được mục này.';
  if (state === 'REJECTED') return runs.find((d) => d.status === 'DONE')?.reviewNote ?? 'Bạn đã đánh dấu cần sửa.';
  if (state === 'WAITING') return 'Bản nháp đang chờ bạn duyệt.';
  if (state === 'PENDING') return 'Agent đang soạn.';
  return 'Chưa có kết quả nào được duyệt vào mục này.';
}

export function TaskTodo({ bidId, tasks }: { bidId: string; tasks: Task[] }) {
  const open = tasks.filter((t) => t.state !== 'APPROVED');
  return (
    <Panel title="Cần bạn xử lý">
      {open.length === 0 && <p>Cả {tasks.length} mục đã được phê duyệt trong phạm vi soạn của Hub.</p>}
      <ul className="divide-line grid divide-y">
        {open.map((t) => (
          <li key={t.kind} className="flex flex-wrap items-center gap-3 py-2">
            <Tag tone={AGENT_STATES[t.state].tone}>{AGENT_STATES[t.state].label}</Tag>
            <div className="min-w-0 flex-1 basis-48">
              <p className="font-semibold">{t.title}</p>
              <p className="text-muted wrap-break-word">{reasonOf(t)}</p>
            </div>
            <Link to={hubLink(bidId, { tab: 'docs', doc: t.kind })} className="text-primary font-semibold hover:underline">
              {AGENT_ACTIONS[t.state]}
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
