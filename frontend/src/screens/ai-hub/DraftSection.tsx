import { Link } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { DraftReview } from '@/components/DraftReview';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { SourceList } from '@/components/SourceList';
import { Tag } from '@/components/Tag';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import { Button } from '@/components/Button';
import { useSession } from '@/lib/session';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import { AGENT_STATES, type AgentState, type Section } from '@/lib/agents';
import { VersionList } from './VersionList';

type Props = {
  bid: Bid;
  section: Section;
  state: AgentState;
  /** Các bản nháp của mục này, mới nhất ở trên. */
  drafts: Draft[];
  /** Phiên bản đang xem. Bỏ trống thì xem bản dùng được gần nhất. */
  shownId?: string;
  onShow: (id: string) => void;
  onReviewed: () => void;
  /** Chỉ mục nào người dùng tự bảo AI soạn được mới có. */
  onDraft?: () => void;
  drafting?: boolean;
};

/** Bản nháp trình bày như một trang giấy. Bản dài thì cuộn bên trong. */
function Paper({ title, tender, draft }: { title: string; tender: string; draft: Draft }) {
  return (
    <div className="bg-canvas rounded-control max-h-[36rem] overflow-y-auto p-3 sm:p-5">
      <article className="bg-surface border-line mx-auto min-h-96 max-w-2xl border p-6 wrap-break-word sm:p-10">
        <h3 className="text-center text-base font-semibold uppercase">{title}</h3>
        <p className="text-muted mt-1 mb-4 text-center">Gói thầu: {tender}</p>
        <p className="whitespace-pre-wrap">{draft.content}</p>
      </article>
    </div>
  );
}

type PreviewProps = { bidId: string; title: string; tender: string; latest?: Draft; shown?: Draft; old: boolean };

/** Cột xem trước: lỗi của lần chạy gần nhất, rồi trang giấy. */
function Preview({ bidId, title, tender, latest, shown, old }: PreviewProps) {
  return (
    <div aria-live="polite" className="grid min-w-0 gap-3">
      {latest?.status === 'FAILED' && <Alert>{latest.failureReason ?? 'AI chưa soạn được mục này.'}</Alert>}
      {old && <p className="text-warning font-semibold">Đang xem phiên bản cũ, chỉ để đọc.</p>}
      {shown ? (
        <Panel title="Xem trước tài liệu" action={<AiModeTag mode={shown.aiMode} />}>
          <Paper title={title} tender={tender} draft={shown} />
        </Panel>
      ) : (
        <EmptyState
          title="Chưa có bản nháp"
          description="Mục này nhận kết quả khi task ở AI Hub được duyệt."
          action={<LinkButton to={hubLink(bidId, { tab: 'tasks' })}>Đến phòng làm việc</LinkButton>}
        />
      )}
    </div>
  );
}

/** Căn cứ trong HSMT của bản đang xem, và lối sang bảng đối chiếu. */
function Grounds({ tenderId, draft }: { tenderId: string; draft: Draft }) {
  return (
    <Panel title="Căn cứ">
      <SourceList sources={draft.citations} />
      <Link
        to={`/tenders/${tenderId}/dossier`}
        className="text-primary mt-2 inline-block font-semibold hover:underline"
      >
        Đối chiếu yêu cầu của cả gói
      </Link>
    </Panel>
  );
}

type HeaderProps = { section: Section; state: AgentState; version: number };

function Header({ section, state, version }: HeaderProps) {
  return (
    <div className="rounded-panel border-line bg-surface flex flex-wrap items-center gap-3 border px-4 py-3">
      <div className="min-w-0 flex-1">
        <h2>{section.title}</h2>
        <p className="text-muted">
          {section.agent} · {version ? `Phiên bản ${version}` : 'Chưa có phiên bản'}
        </p>
      </div>
      <Tag tone={AGENT_STATES[state].tone}>{AGENT_STATES[state].label}</Tag>
    </div>
  );
}

/** Màn review một tài liệu: xem trước bên trái, căn cứ và quyết định bên phải. */
export function DraftSection({ bid, section, state, drafts, shownId, onShow, onReviewed, ...draft }: Props) {
  const latest = drafts[0];
  // Lần soạn lại bị lỗi thì vẫn giữ bản dùng được gần nhất trên màn hình.
  const versions = drafts.filter((d) => d.status === 'DONE');
  const ready = versions[0];
  const canReview = useSession()?.user.role === 'ADMIN';
  const shown = versions.find((d) => d.id === shownId) ?? ready;
  // Chỉ duyệt được bản mới nhất, bản cũ chỉ để đọc.
  const old = shown !== ready;

  return (
    <>
      <Header section={section} state={state} version={shown ? versions.length - versions.indexOf(shown) : 0} />
      {draft.onDraft && (
        <div className="flex flex-wrap items-center justify-end gap-3">
          <p className="text-muted">Giá dự thầu để trống. Người lập hồ sơ tự điền trước khi nộp.</p>
          <Button busy={draft.drafting} busyLabel="Đang soạn…" onClick={draft.onDraft}>
            AI soạn đơn dự thầu
          </Button>
        </div>
      )}
      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <Preview
          bidId={bid.id}
          title={section.title}
          tender={bid.tender.name}
          latest={latest}
          shown={shown}
          old={old}
        />
        <aside aria-label="Review" className="grid gap-3">
          {shown && <Grounds tenderId={bid.tender.id} draft={shown} />}
          {ready && !old && (
            <DraftReview
              key={ready.id}
              draft={ready}
              canReview={canReview}
              title={section.title}
              onReview={(approved, note) => aiHubApi.reviewDraft(ready.id, { approved, note })}
              onReviewed={onReviewed}
            />
          )}
          <VersionList versions={versions} shownId={shown?.id} onShow={onShow} />
        </aside>
      </div>
    </>
  );
}
