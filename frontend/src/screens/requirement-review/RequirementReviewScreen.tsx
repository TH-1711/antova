import { useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { api } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { ConfirmSummary } from './ConfirmSummary';
import { EmptyReview } from './EmptyReview';
import { ReviewHeader } from './ReviewHeader';
import { ReviewWorkspace } from './ReviewWorkspace';
import { useRequirements } from './useRequirements';
import { useSelection } from './useSelection';

export function RequirementReviewScreen() {
  const { tenderId = '' } = useParams();
  // Đổi gói thầu thì dựng lại, để không còn dữ liệu của gói trước.
  return <Review key={tenderId} tenderId={tenderId} />;
}

function Review({ tenderId }: { tenderId: string }) {
  const { loaded, error, newest, redoing, aiMode, requirements, reload, apply } = useRequirements(tenderId);
  const selection = useSelection(requirements);
  // Để hiện mã gói và hạn đóng thầu. Tải lỗi thì bỏ các dòng đó, phần xác nhận vẫn làm được.
  const { data: tender } = useQuery(tenderId, (signal) => api.tender(tenderId, signal));
  const back = `/tenders/${tenderId}`;
  const backToDetail = <BackLink to={back}>Về trang chi tiết gói thầu</BackLink>;
  const shared = { requirements, redoing, aiMode };

  return (
    <>
      <BackLink to={back}>Chi tiết gói thầu</BackLink>
      <ReviewHeader tender={tender} requirements={requirements} />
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
      {!loaded && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải yêu cầu…
        </p>
      )}
      {loaded && !selection.selected && <EmptyReview newest={newest} action={backToDetail} />}
      {selection.summary && <ConfirmSummary {...shared} tenderId={tenderId} closingAt={tender?.closingAt} />}
      {selection.selected && !selection.summary && (
        <ReviewWorkspace
          {...shared}
          tenderId={tenderId}
          selection={selection}
          selected={selection.selected}
          onSaved={apply}
        />
      )}
    </>
  );
}
