import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { bidApi } from '@/lib/bids';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';
import { StageBar } from './StageBar';

/** Phần gắn với lượt dự thầu: giai đoạn, file đã tải lên, hồ sơ đã khóa. Đổi scored thì hỏi lại giai đoạn. */
export function BidSection({ tenderId, scored }: { tenderId: string; scored: boolean }) {
  const { data, error, reload } = useQuery(tenderId, (signal) => bidApi.ofTender(tenderId, signal));
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return null;
  const bid = data[0];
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
          Hồ sơ đã khóa vì gói đã nộp. Bảng dưới chấm theo dữ liệu hiện tại và không được lưu đè.
        </p>
      )}
      <UploadedFiles bidId={bid.id} />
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
