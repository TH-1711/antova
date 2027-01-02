import { useParams, useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { aiHubApi } from '@/lib/aiHub';
import { bidApi, type Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { useQuery } from '@/lib/useQuery';
import { useRuns } from '@/lib/useRuns';
import { DraftBoard } from './DraftBoard';
import { Office } from './Office';
import { TeamTab } from './TeamTab';

function Documents({ bid }: { bid: Bid }) {
  const hub = useRuns(bid.id, (signal) => aiHubApi.drafts(bid.id, signal));
  if (hub.error && !hub.loaded) return <Alert>{hub.error}</Alert>;
  if (!hub.loaded) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải tài liệu…
      </p>
    );
  }
  return <DraftBoard bid={bid} hub={hub} />;
}

const TABS = [
  { key: '', label: 'Phòng làm việc', body: Office },
  { key: 'docs', label: 'Tài liệu', body: Documents },
  { key: 'team', label: 'Đội agent', body: TeamTab },
] as const;

function Workspace({ bid }: { bid: Bid }) {
  const [params] = useSearchParams();
  const active = TABS.find((t) => t.key === params.get('tab')) ?? TABS[0];
  return (
    <>
      <PageHeader
        title={bid.tender.name}
        code={`AI Hub · ${bid.tender.code}`}
        action={
          <div className="flex flex-wrap gap-2">
            <LinkButton to="/ai-hub/ask">Hỏi phòng ban</LinkButton>
            <LinkButton to={`/tenders/${bid.tender.id}`}>Mở gói thầu</LinkButton>
          </div>
        }
      />
      <TabLinks
        label="Phần của AI Hub"
        tabs={TABS.map((t) => ({
          to: hubLink(bid.id, t.key ? { tab: t.key } : undefined),
          label: t.label,
          active: t === active,
        }))}
      />
      <active.body bid={bid} />
    </>
  );
}

export function AiHubScreen() {
  const { bidId = '' } = useParams();
  const { data, error, loading, reload } = useQuery(`bid:${bidId}`, (signal) => bidApi.get(bidId, signal));
  return (
    <>
      <BackLink to="/ai-hub">Danh sách Hub</BackLink>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!error && loading && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải gói thầu…
        </p>
      )}
      {!error && !loading && data && <Workspace key={data.id} bid={data} />}
    </>
  );
}
