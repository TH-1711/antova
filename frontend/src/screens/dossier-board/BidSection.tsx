import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { lockedBecause } from '@/lib/bids';
import { LinkButton } from '@/components/LinkButton';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';
import { StageBar } from './StageBar';
import type { useTenderBid } from './useTenderBid';

type Props = { tenderId: string; scored: boolean; tenderBid: ReturnType<typeof useTenderBid> };

/** Phần gắn với lượt dự thầu: giai đoạn, file đã tải lên, hồ sơ đã khóa. Đổi scored thì hỏi lại giai đoạn. */
export function BidSection({ tenderId, scored, tenderBid }: Props) {
  const { bid, loaded, error, reload } = tenderBid;
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!loaded) return null;
  if (!bid) {
    return (
      <p>
        Gói này chưa có trong Quản lý dự thầu, nên chưa lưu được file và kết quả.{' '}
        <Link to={`/tenders/${tenderId}`} className="text-primary inline-flex min-h-11 items-center underline">
          Thêm vào dự thầu
        </Link>
      </p>
    );
  }
  return (
    <>
      <StageBar bidId={bid.id} refreshKey={String(scored)} />
      {bid.dossierLocked && (
        <p className="text-warning font-semibold">
          {lockedBecause(bid)}. Bảng dưới chấm theo dữ liệu hiện tại và không được lưu đè.
        </p>
      )}
      <UploadedFiles bidId={bid.id} />
      <div>
        <LinkButton to={`/dossiers/${bid.id}/approval`}>Duyệt và tải bộ hồ sơ</LinkButton>
      </div>
    </>
  );
}

function UploadedFiles({ bidId }: { bidId: string }) {
  const { data, error } = useQuery(bidId, (signal) => dossiersApi.files(bidId, signal));
  if (error) return <Alert>{error}</Alert>;
  if (!data || data.length === 0) return null;
  return (
    <p className="wrap-anywhere">
      Hồ sơ có {data.length} file: {data.map((f) => f.fileName).join(', ')}. Kết quả chưa đọc nội dung file.
    </p>
  );
}
