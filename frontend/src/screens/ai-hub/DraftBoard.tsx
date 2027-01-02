import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { BackLink } from '@/components/BackLink';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { DocumentList } from './DocumentList';
import { ItemList } from './ItemList';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { dossierItemApi } from '@/lib/dossierItems';
import { useQuery } from '@/lib/useQuery';
import { DraftSection } from './DraftSection';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import { useSession } from '@/lib/session';
import type { useRuns } from '@/lib/useRuns';
import { SECTIONS, agentState, type Section } from '@/lib/agents';

export type HubRuns = ReturnType<typeof useRuns<Draft>>;

type ReviewProps = { bid: Bid; hub: HubRuns; section: Section; itemId?: string };

function Review({ bid, hub, section, itemId }: ReviewProps) {
  const mine = hub.runs.filter((d) => (itemId ? d.dossierItemId === itemId : d.kind === section.kind));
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
        state={agentState(mine, section.kind)}
        drafts={mine}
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
  const doc = params.get('doc');
  const items = useQuery(`items:${bid.id}:${doc ?? ''}`, (signal) => dossierItemApi.list(bid.id, signal));
  if (items.error) return <Alert action={<Button onClick={items.reload}>Tải lại</Button>}>{items.error}</Alert>;
  if (!items.data) {
    return (
      <p role="status" className="text-muted">
        Đang tải bộ hồ sơ…
      </p>
    );
  }
  const item = items.data.find((i) => i.id === doc);
  const section = item?.draftKind
    ? { kind: item.draftKind, title: item.name, agent: 'Theo task đã duyệt', icon: 'pen' as const }
    : SECTIONS.find((s) => s.kind === doc);
  if (section) return <Review key={doc} bid={bid} hub={hub} section={section} itemId={item?.id} />;
  if (items.data.length === 0) return <DocumentList bid={bid} drafts={hub.runs} />;
  return <ItemList bidId={bid.id} locked={Boolean(bid.lockReason)} items={items.data} drafts={hub.runs} onChanged={items.reload} />;
}
