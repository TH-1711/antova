import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { SourceLink } from '@/components/SourceLink';
import { failureOf, type Extraction, type Requirement } from '@/lib/api';

type Props = { tenderId: string; found: Requirement[]; newest?: Extraction };

export function RequiredList({ tenderId, found, newest }: Props) {
  if (found.length === 0) return <NothingFound tenderId={tenderId} newest={newest} />;
  const review = `/tenders/${tenderId}/requirements`;
  const confirmed = found.filter((r) => r.confirmed);
  const waiting = found.length - confirmed.length;
  if (confirmed.length === 0) {
    return (
      <EmptyState
        title="Chưa xác nhận yêu cầu nào"
        description={`Còn ${waiting} yêu cầu chờ bạn xác nhận.`}
        action={<LinkButton to={review}>Xác nhận yêu cầu</LinkButton>}
      />
    );
  }

  return (
    <>
      <ul className="grid grid-cols-1 gap-2">
        {confirmed.map((r) => (
          <li key={r.id} className="border-line flex items-center gap-3 border-b pb-2">
            <span className="text-muted">
              <Icon name="check" />
            </span>
            <span className="min-w-0 flex-1 text-base wrap-break-word">{r.name}</span>
            <SourceLink to={`${review}?r=${r.id}`}>
              Trang {r.page}
              <span className="sr-only">, {r.name}</span>
            </SourceLink>
          </li>
        ))}
      </ul>
      <p className="text-muted">Dấu tích: yêu cầu bạn đã xác nhận.</p>
      {waiting > 0 && (
        <p className="text-warning font-semibold">
          Còn {waiting} yêu cầu chờ bạn xác nhận.{' '}
          <Link to={review} className="text-primary inline-flex min-h-11 items-center underline">
            Xác nhận yêu cầu
          </Link>
        </p>
      )}
    </>
  );
}

/** Chưa có yêu cầu nào: AI đang đọc, lần trích bị lỗi, hoặc chưa trích gì. */
function NothingFound({ tenderId, newest }: { tenderId: string; newest?: Extraction }) {
  const failure = failureOf(newest);
  const action = <LinkButton to={`/tenders/${tenderId}`}>Về trang chi tiết gói thầu</LinkButton>;
  if (failure) return <Alert action={action}>{failure}</Alert>;
  const reading = newest?.status === 'PENDING';
  return (
    <div role="status">
      <EmptyState
        title={reading ? 'AI đang đọc HSMT…' : 'Chưa có yêu cầu nào'}
        description={
          reading
            ? 'Danh sách sẽ tự hiện khi AI đọc xong.'
            : 'Trích yêu cầu ở trang chi tiết gói thầu rồi quay lại đây.'
        }
        action={action}
      />
    </div>
  );
}
