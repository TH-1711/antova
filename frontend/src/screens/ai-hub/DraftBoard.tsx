import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { BackLink } from '@/components/BackLink';
import { aiHubApi } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { DocumentList } from './DocumentList';
import { DraftSection } from './DraftSection';
import type { HubRuns } from './HubWorkspace';
import { SECTIONS, agentState, type Section } from '@/lib/agents';

type ReviewProps = { bid: Bid; hub: HubRuns; section: Section };

function Review({ bid, hub, section }: ReviewProps) {
  const [versionId, setVersionId] = useState<string>();
  return (
    <>
      <BackLink to={`/ai-hub?bid=${bid.id}&tab=docs`}>Bộ hồ sơ</BackLink>
      <DraftSection
        bid={bid}
        section={section}
        state={agentState(hub.runs, section.kind)}
        drafts={hub.runs.filter((d) => d.kind === section.kind)}
        shownId={versionId}
        locked={hub.running}
        onShow={setVersionId}
        onWrite={() => {
          setVersionId(undefined);
          void hub.start(() => aiHubApi.requestDraft(bid.id, section.kind));
        }}
        onReviewed={hub.reload}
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
