import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { formatDateTime } from '@/lib/format';
import { taskApi } from '@/lib/tasks';
import { useQuery } from '@/lib/useQuery';

function Runs({ taskId }: { taskId: string }) {
  const { data, error } = useQuery(`task-runs:${taskId}`, (signal) => taskApi.runs(taskId, signal));
  if (error) return <Alert>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải lịch sử…
      </p>
    );
  }
  if (data.length === 0) return <p className="text-muted">Chưa có lần chạy nào có kết quả.</p>;
  return (
    <ul className="grid gap-2">
      {[...data].reverse().map((run) => (
        <li key={run.seq} className="rounded-control bg-canvas min-w-0 px-3 py-2">
          <p className="text-muted text-sm">
            Lần {run.seq} · {run.byAi ? run.author : `${run.author} nộp`} · {formatDateTime(run.createdAt)}
            {run.factsVersion > 0 && ` · số liệu bản ${run.factsVersion}`}
          </p>
          <p className="max-h-48 overflow-y-auto whitespace-pre-wrap wrap-break-word">{run.result}</p>
        </li>
      ))}
    </ul>
  );
}

/** Các bản trước của task. Chỉ tải khi người dùng mở. */
export function RunHistory({ taskId }: { taskId: string }) {
  const [open, setOpen] = useState(false);
  return (
    <div className="grid justify-items-start gap-2">
      <Button aria-expanded={open} onClick={() => setOpen(!open)}>
        {open ? 'Ẩn lịch sử lần chạy' : 'Lịch sử lần chạy'}
      </Button>
      {open && (
        <div className="w-full">
          <Runs taskId={taskId} />
        </div>
      )}
    </div>
  );
}
