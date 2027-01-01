import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { DeadlineTag } from '@/components/DeadlineTag';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { Tag } from '@/components/Tag';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import { BID_STATUS, type Bid } from '@/lib/bids';
import { useRuns } from '@/lib/useRuns';
import { DraftBoard } from './DraftBoard';
import { HubOverview } from './HubOverview';
import { HubTasks } from './HubTasks';
import { HUB_STATES, hubState } from '@/lib/agents';

export type HubRuns = ReturnType<typeof useRuns<Draft>>;

const TABS = [
  { id: 'overview', label: 'Tổng quan' },
  { id: 'tasks', label: 'Nhiệm vụ' },
  { id: 'docs', label: 'Tài liệu' },
];

function TabContent({ tab, bid, hub }: { tab: string; bid: Bid; hub: HubRuns }) {
  if (hub.error && !hub.loaded) return <Alert>{hub.error}</Alert>;
  if (!hub.loaded) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải hồ sơ của Hub…
      </p>
    );
  }
  if (tab === 'tasks') return <HubTasks bid={bid} drafts={hub.runs} />;
  if (tab === 'docs') return <DraftBoard bid={bid} hub={hub} />;
  return <HubOverview bid={bid} drafts={hub.runs} />;
}

/** Nơi quản lý đội agent đang làm việc cho một gói. */
export function HubWorkspace({ bid }: { bid: Bid }) {
  const [params] = useSearchParams();
  const tab = params.get('tab') ?? 'overview';
  const hub = useRuns(bid.id, (signal) => aiHubApi.drafts(bid.id, signal));
  const state = HUB_STATES[hubState(hub.runs)];
  return (
    <>
      <PageHeader
        title={bid.tender.name}
        code={`${bid.tender.code} · ${bid.tender.investor}`}
        action={
          <div className="flex flex-wrap items-center gap-2">
            {hub.loaded && <Tag tone={state.tone}>{state.label}</Tag>}
            <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>
            <DeadlineTag closingAt={bid.tender.closingAt} />
            <LinkButton to={`/risk-radar?bid=${bid.id}`}>Xem rủi ro của gói</LinkButton>
          </div>
        }
      />
      <TabLinks
        label="Phần của Hub"
        tabs={TABS.map((t) => ({ to: `/ai-hub?bid=${bid.id}&tab=${t.id}`, label: t.label, active: t.id === tab }))}
      />
      {hub.error && hub.loaded && <Alert>{hub.error}</Alert>}
      <TabContent tab={tab} bid={bid} hub={hub} />
    </>
  );
}
