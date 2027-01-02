import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { aiHubApi } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { useBidChoice } from '@/lib/useBidChoice';
import { useRuns } from '@/lib/useRuns';
import { DraftBoard } from './DraftBoard';
import { Office } from './Office';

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

function Workspace({ bid }: { bid: Bid }) {
  const [params] = useSearchParams();
  const docs = params.get('tab') === 'docs';
  return (
    <>
      <TabLinks
        label="Phần của AI Hub"
        tabs={[
          { to: `/ai-hub?bid=${bid.id}`, label: 'Phòng làm việc', active: !docs },
          { to: `/ai-hub?bid=${bid.id}&tab=docs`, label: 'Tài liệu', active: docs },
        ]}
      />
      {docs ? <Documents bid={bid} /> : <Office bid={bid} />}
    </>
  );
}

export function AiHubScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader
        title="AI Hub"
        description="Mỗi phòng ban có một agent. Bạn giao việc, agent chuẩn bị, bạn duyệt."
        action={
          <div className="flex flex-wrap gap-2">
            <LinkButton to="/ai-hub/ask">Hỏi phòng ban</LinkButton>
            <LinkButton to="/ai-hub/agents">Cấu hình agent</LinkButton>
          </div>
        }
      />
      <BidPicker {...choice}>{(bid) => <Workspace key={bid.id} bid={bid} />}</BidPicker>
    </>
  );
}
