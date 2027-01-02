import { useParams, useSearchParams } from 'react-router';
import { DeadlineTag } from '@/components/DeadlineTag';
import { formatDate } from '@/lib/format';
import { HubNext } from './HubNext';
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
import { HubLog } from './HubLog';
import { HubOverview } from './HubOverview';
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
  { key: '', label: 'Tổng quan', icon: 'list' as const, body: HubOverview },
  { key: 'team', label: 'Đội Agent', icon: 'users' as const, body: TeamTab },
  { key: 'tasks', label: 'Công việc & yêu cầu', icon: 'clipboard' as const, body: Office },
  { key: 'docs', label: 'Tài liệu', icon: 'folder' as const, body: Documents },
  { key: 'log', label: 'Nhật ký', icon: 'clock' as const, body: HubLog },
] as const;

/** Đường dẫn có chọn phòng hay task mà không ghi tab thì mở chỗ làm việc. */
function tabKey(params: URLSearchParams) {
  const tab = params.get('tab');
  if (tab) return tab;
  return params.has('dept') || params.has('task') ? 'tasks' : '';
}

function Workspace({ bid }: { bid: Bid }) {
  const [params] = useSearchParams();
  const active = TABS.find((t) => t.key === tabKey(params)) ?? TABS[0];
  return (
    <>
      <PageHeader
        title={bid.tender.name}
        code={`${bid.tender.code} · Hạn đóng ${formatDate(bid.tender.closingAt)}`}
        action={
          <div className="flex flex-wrap items-center gap-2">
            <DeadlineTag closingAt={bid.tender.closingAt} />
            <LinkButton to={`/tenders/${bid.tender.id}`}>Mở gói thầu</LinkButton>
            <LinkButton to={hubLink(bid.id, { tab: 'team' })}>Cấu hình</LinkButton>
            <LinkButton to={hubLink(bid.id, { tab: 'docs' })} variant="primary">
              Bộ hồ sơ
            </LinkButton>
          </div>
        }
      />
      {active.key === '' && <HubNext bid={bid} />}
      <TabLinks
        label="Phần của AI Hub"
        tabs={TABS.map((t) => ({
          to: hubLink(bid.id, t.key ? { tab: t.key } : undefined),
          icon: t.icon,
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
