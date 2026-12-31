import type { ReactNode } from 'react';
import { useLocation, useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LoadingCard } from '@/components/LoadingCard';
import { Panel } from '@/components/Panel';
import { api, failureOf, latestDone, type Extraction } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { DossierHeader } from './DossierHeader';
import { GradeResults } from './GradeResults';
import { StageBar } from './StageBar';
import { useScore } from './useScore';

export function DossierBoardScreen() {
  const { tenderId = '' } = useParams();
  // Đổi gói thầu thì dựng lại, để không còn dữ liệu của gói trước.
  return <Board key={tenderId} tenderId={tenderId} />;
}

/** Yêu cầu của lần trích xong mới nhất. */
function useDossier(tenderId: string) {
  const { data, error, reload } = useQuery(
    tenderId,
    (signal) => api.extractions(tenderId, signal),
    // AI đang đọc thì hỏi tiếp, để bản mới tự hiện.
    (list) => list[0]?.status === 'PENDING',
  );
  const latest = latestDone(data ?? []);

  return {
    loaded: data !== undefined,
    error,
    reload,
    newest: data?.[0],
    redoing: data?.[0]?.status === 'PENDING',
    aiMode: latest?.aiMode ?? null,
    requirements: latest?.requirements ?? [],
  };
}

function Board({ tenderId }: { tenderId: string }) {
  const { loaded, error, reload, newest, redoing, aiMode, requirements } = useDossier(tenderId);
  const scoring = useScore(tenderId, requirements);
  // Chấm lỗi có thể vì yêu cầu đã đổi ở nơi khác, nên tải lại cả yêu cầu rồi mới chấm.
  const rescore = () => {
    reload();
    scoring.reload();
  };
  const hasRows = requirements.length > 0;
  // Để hiện mã gói và hạn đóng thầu. Tải lỗi thì bỏ các dòng đó, bảng vẫn hiện.
  const { data: tender } = useQuery(tenderId, (signal) => api.tender(tenderId, signal));
  const back = `/tenders/${tenderId}`;
  const backToDetail = <BackLink to={back}>Về trang chi tiết gói thầu</BackLink>;

  return (
    <>
      <BackLink to={back}>Chi tiết gói thầu</BackLink>
      <DossierHeader
        tender={tender}
        grade={hasRows ? scoring.grade : null}
        uploadTo={`${back}/dossier/upload`}
      />
      <PickedFiles />
      {error && (
        <Alert
          action={
            <div className="flex flex-wrap gap-3">
              <Button onClick={reload}>Tải lại</Button>
              {backToDetail}
            </div>
          }
        >
          {error}
        </Alert>
      )}
      {!loaded && !error && <LoadingCard>Đang tải bảng hồ sơ…</LoadingCard>}
      {loaded && !hasRows && <EmptyDossier newest={newest} action={backToDetail} />}
      {hasRows && (
        <>
          {newest?.status === 'FAILED' && <Alert>Trích lại bị lỗi. Bảng đang dùng kết quả của lần trích trước.</Alert>}
          <StageBar />
          <GradeResults
            tenderId={tenderId}
            scoring={scoring}
            onReload={rescore}
            aiMode={aiMode}
            redoing={redoing}
          />
        </>
      )}
    </>
  );
}

/** Tên các file vừa chọn ở màn Tải hồ sơ lên. */
function PickedFiles() {
  const files = (useLocation().state as { files?: string[] } | null)?.files ?? [];
  if (files.length === 0) return null;
  return (
    <p className="wrap-anywhere">
      Bạn đã chọn {files.length} file: {files.join(', ')}. Kết quả chưa đọc nội dung file.
    </p>
  );
}

/** Chưa có yêu cầu để chấm: AI đang đọc, lần trích bị lỗi, hoặc chưa trích gì. */
function EmptyDossier({ newest, action }: { newest?: Extraction; action: ReactNode }) {
  const failure = failureOf(newest);
  if (failure) return <Alert action={action}>{failure}</Alert>;
  const reading = newest?.status === 'PENDING';
  return (
    <Panel>
      <div role="status">
        <EmptyState
          title={reading ? 'AI đang đọc HSMT…' : 'Chưa có yêu cầu nào'}
          description={
            reading
              ? 'Bảng hồ sơ sẽ tự hiện khi AI đọc xong.'
              : 'Trích yêu cầu ở trang chi tiết gói thầu rồi quay lại đây.'
          }
          action={action}
        />
      </div>
    </Panel>
  );
}
