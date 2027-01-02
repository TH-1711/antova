import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { BackLink } from '@/components/BackLink';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { DocumentList } from './DocumentList';
import { DraftSection } from './DraftSection';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import { useSession } from '@/lib/session';
import type { useRuns } from '@/lib/useRuns';
import { SECTIONS, agentState, type Section } from '@/lib/agents';

export type HubRuns = ReturnType<typeof useRuns<Draft>>;

type ReviewProps = { bid: Bid; hub: HubRuns; section: Section };

function Review({ bid, hub, section }: ReviewProps) {
  const [versionId, setVersionId] = useState<string>();
  const admin = useSession()?.user.role === 'ADMIN';
  // Đơn dự thầu do Bid Manager soạn, không phụ thuộc phòng nào.
  const request = () => void hub.start(() => aiHubApi.requestDraft(bid.id, section.kind));
  return (
    <>
      <BackLink to={hubLink(bid.id, { tab: 'docs' })}>Bộ hồ sơ</BackLink>
      <DraftSection
        bid={bid}
        section={section}
        state={agentState(hub.runs, section.kind)}
        drafts={hub.runs.filter((d) => d.kind === section.kind)}
        shownId={versionId}
        onShow={setVersionId}
        onReviewed={hub.reload}
        onDraft={admin && section.kind === 'COVER_LETTER' ? request : undefined}
        drafting={hub.running}
      />
    </>
  );
}

/** Tab Tài liệu: không chọn file thì hiện cả bộ hồ sơ, chọn thì mở màn review. */
export function DraftBoard({ bid, hub }: { bid: Bid; hub: HubRuns }) {
  const [params] = useSearchParams();
  const section = SECTIONS.find((s) => s.kind === params.get('doc'));
  if (!section) return <DocumentList bid={bid} drafts={hub.runs} />;
  return <Review key={section.kind} bid={bid} hub={hub} section={section} />;
}
