import { useParams } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { DeadlineTag } from '@/components/DeadlineTag';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { api, failureOf, latestDone, type Tender } from '@/lib/api';
import { formatMoney, isClosed } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { useRuns } from '@/lib/useRuns';
import { AssessmentReport } from './AssessmentReport';
import { DecisionBar } from './DecisionBar';

function Body({ tender }: { tender: Tender }) {
  const runs = useRuns(tender.id, (signal) => api.extractions(tender.id, signal));
  const done = latestDone(runs.runs);
  const failure = failureOf(runs.runs[0]);
  const request = () => void runs.start(() => api.requestExtraction(tender.id));
  if (!runs.loaded) return <p role="status">Đang tải đánh giá…</p>;
  if (!done) {
    return (
      <Panel>
        {(runs.error || failure) && <Alert>{runs.error || failure}</Alert>}
        <EmptyState
          title={runs.running ? 'AI đang đọc HSMT' : 'Gói này chưa được đánh giá'}
          action={
            <Button variant="primary" busy={runs.running} busyLabel="Đang đánh giá…" onClick={request}>
              Đánh giá năng lực
            </Button>
          }
        />
      </Panel>
    );
  }
  const unread = done.requirements.filter((r) => !r.confirmed).length;
  return (
    <>
      <div className="flex flex-wrap items-center gap-3">
        <p className="font-semibold">AI đã trích {done.requirements.length} tiêu chí từ HSMT</p>
        <AiModeTag mode={done.aiMode} />
        <LinkButton to={`/tenders/${tender.id}/requirements`}>
          {unread > 0 ? `Xác nhận ${unread} tiêu chí còn lại` : 'Xem yêu cầu và căn cứ'}
        </LinkButton>
      </div>
      <AssessmentReport tenderId={tender.id} requirements={done.requirements} />
    </>
  );
}

export function AssessmentScreen() {
  const { tenderId = '' } = useParams();
  const { data, error } = useQuery(`assess|${tenderId}`, (signal) => api.tender(tenderId, signal));
  return (
    <>
      <BackLink to="/tenders">Thông tin thầu</BackLink>
      {error && <Alert>{error}</Alert>}
      {data && (
        <>
          <PageHeader
            title={data.name}
            code={`Đánh giá năng lực · ${data.code} · ${formatMoney(data.estimatedPrice)}`}
            action={<DeadlineTag closingAt={data.closingAt} />}
          />
          <Body key={data.id} tender={data} />
          <DecisionBar tenderId={data.id} closed={isClosed(data.closingAt)} />
        </>
      )}
    </>
  );
}
