import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { Tag } from '@/components/Tag';
import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { AGENT_STATES, SECTIONS, agentState, type AgentState, type Section } from '@/lib/agents';
import { useHubs, type Hub } from './useHubs';

const STAGES: readonly { label: string; states: AgentState[]; color: string }[] = [
  { label: 'Đã duyệt', states: ['APPROVED'], color: 'bg-success' },
  { label: 'Chờ duyệt', states: ['WAITING'], color: 'bg-warning' },
  { label: 'Cần xử lý lại', states: ['REJECTED', 'FAILED'], color: 'bg-danger' },
  { label: 'Đang làm', states: ['PENDING'], color: 'bg-sky' },
  { label: 'Chưa bắt đầu', states: ['MISSING'], color: 'bg-line' },
];

const stageOf = (state: AgentState) => STAGES.findIndex((s) => s.states.includes(state));

type Job = { hub: Hub; state: AgentState };

/** Một ô cho mỗi công việc, xếp từ đã xong tới chưa làm. */
function Progress({ jobs }: { jobs: Job[] }) {
  const sorted = [...jobs].sort((a, b) => stageOf(a.state) - stageOf(b.state));
  const counts = STAGES.map((s) => ({ ...s, count: jobs.filter((j) => s.states.includes(j.state)).length }));
  return (
    <>
      <div aria-hidden className="flex gap-1">
        {sorted.map((j) => (
          <span key={j.hub.bid.id} className={`h-2.5 flex-1 rounded-full ${STAGES[stageOf(j.state)]?.color}`} />
        ))}
      </div>
      <ul className="flex flex-wrap gap-x-3 gap-y-1 text-xs">
        {counts
          .filter((s) => s.count > 0)
          .map((s) => (
            <li key={s.label} className="flex items-center gap-1">
              <span aria-hidden className={`size-2 rounded-full ${s.color}`} />
              {s.label}: <strong>{s.count}</strong>
            </li>
          ))}
      </ul>
    </>
  );
}

function JobList({ section, jobs, currentId }: { section: Section; jobs: Job[]; currentId: string }) {
  return (
    <ul className="divide-line border-line max-h-72 divide-y overflow-y-auto border-t">
      {jobs.map(({ hub, state }) => (
        <li key={hub.bid.id}>
          <Link
            to={`/ai-hub?bid=${hub.bid.id}&tab=docs&doc=${section.kind}`}
            className={`hover:text-primary grid justify-items-start gap-1 p-2 ${hub.bid.id === currentId ? 'bg-wash' : ''}`}
          >
            <span className="font-semibold">{hub.bid.tender.name}</span>
            <span className="flex flex-wrap items-center gap-2">
              <Tag tone={AGENT_STATES[state].tone}>{AGENT_STATES[state].label}</Tag>
              {hub.bid.id === currentId && <span className="text-primary text-xs font-semibold">Gói đang mở</span>}
            </span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

function AgentCard({ section, hubs, currentId }: { section: Section; hubs: Hub[]; currentId?: string }) {
  const jobs = hubs.map((hub) => ({ hub, state: agentState(hub.drafts, section.kind) }));
  const done = jobs.filter((j) => j.state === 'APPROVED').length;
  return (
    <section
      aria-label={section.agent}
      className="rounded-panel border-line bg-surface grid content-start gap-3 border p-4"
    >
      <div className="flex items-center gap-3">
        <span className="bg-wash text-primary grid size-9 shrink-0 place-items-center rounded-full">
          <Icon name={section.icon} />
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold">{section.agent}</h3>
          <p className="text-muted text-xs">Soạn {section.title}</p>
        </div>
        <p className="text-right">
          <span className="block text-2xl font-semibold tabular-nums">
            {done}/{jobs.length}
          </span>
          <span className="text-muted text-xs">việc đã xong</span>
        </p>
      </div>
      <Progress jobs={jobs} />
      {currentId && <JobList section={section} jobs={jobs} currentId={currentId} />}
    </section>
  );
}

/** Mỗi agent có bao nhiêu việc và đã làm tới đâu. Có currentId thì liệt kê từng việc. */
export function AgentWorkload({ hubs, currentId }: { hubs: Hub[]; currentId?: string }) {
  return (
    <section aria-label="Khối lượng theo agent" className="grid gap-3">
      <div>
        <h2>Khối lượng theo agent</h2>
        <p className="text-muted">
          Gộp {hubs.length} gói. Mỗi gói giao cho mỗi agent một việc, bạn duyệt xong mới tính là xong.
        </p>
      </div>
      <div className="grid items-start gap-3 lg:grid-cols-3">
        {SECTIONS.map((s) => (
          <AgentCard key={s.kind} section={s} hubs={hubs} currentId={currentId} />
        ))}
      </div>
    </section>
  );
}

/** Khối lượng trong chi tiết Hub: gói đang mở đứng đầu, lấy bản nháp mới nhất trên màn hình. */
export function HubWorkload({ bid, drafts }: { bid: Bid; drafts: Draft[] }) {
  const { data, error, reload } = useHubs();
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải khối lượng của các agent…
      </p>
    );
  }
  const others = data.filter((h) => h.bid.id !== bid.id);
  return <AgentWorkload hubs={[{ bid, drafts }, ...others]} currentId={bid.id} />;
}
