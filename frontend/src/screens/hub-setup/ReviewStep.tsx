import { useState } from 'react';
import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { hubApi, hubLink, type HubMember } from '@/lib/hubs';
import { sendApi, type HubFacts, type Unclaimed } from '@/lib/hubSend';
import { taskApi, type Task } from '@/lib/tasks';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { TaskPick } from './TaskPick';
import { UnclaimedList } from './UnclaimedList';

type Data = { members: HubMember[]; facts: HubFacts; unclaimed: Unclaimed[]; tasks: Task[] };

function Review({ bidId, data, reload }: { bidId: string; data: Data; reload: () => void }) {
  const [skipped, setSkipped] = useState<string[]>([]);
  const navigate = useNavigate();
  const { pending, error, run } = useAction();
  const proposed = data.tasks.filter((t) => t.status === 'PROPOSED' && !t.parentId);
  const chosen = proposed.filter((t) => !skipped.includes(t.id)).map((t) => t.id);
  const plan = () =>
    void run(async () => {
      await taskApi.plan(bidId);
      reload();
    });
  const send = () =>
    void run(async () => {
      await sendApi.dispatch(bidId, chosen);
      await navigate(hubLink(bidId));
    });
  const toggle = (id: string) =>
    setSkipped((now) => (now.includes(id) ? now.filter((v) => v !== id) : [...now, id]));
  return (
    <>
      {data.facts.version === 0 && (
        <Alert action={<LinkButton to={`/ai-hub/new?bid=${bidId}&step=facts`}>Chốt số liệu</LinkButton>}>
          Chưa chốt số liệu chung nên chưa gửi được task.
        </Alert>
      )}
      <Panel title="4. Task sẽ gửi" action={<Button onClick={plan}>Đề xuất task từ HSMT</Button>}>
        <TaskPick tasks={proposed} members={data.members} skipped={skipped} onToggle={toggle} />
      </Panel>
      <UnclaimedList bidId={bidId} groups={data.unclaimed} members={data.members} onAssigned={reload} />
      {error && <Alert>{error}</Alert>}
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p className="text-muted">Sẽ chạy {chosen.length} task, mỗi task một lượt AI, cùng lúc tối đa 4.</p>
        <LinkButton to={hubLink(bidId)}>Để sau</LinkButton>
        <Button variant="primary" busy={pending} disabled={chosen.length === 0} onClick={send}>
          Gửi {chosen.length} task
        </Button>
      </div>
    </>
  );
}

export function ReviewStep({ bidId }: { bidId: string }) {
  const { data, error, reload } = useQuery(`hub-review:${bidId}`, async (signal) => {
    const [hub, facts, unclaimed, tasks] = await Promise.all([
      hubApi.get(bidId, signal),
      sendApi.facts(bidId, signal),
      sendApi.unclaimed(bidId, signal),
      taskApi.list(bidId, signal),
    ]);
    return { members: hub.members, facts, unclaimed, tasks };
  });
  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải task…
      </p>
    );
  }
  return <Review bidId={bidId} data={data} reload={reload} />;
}
