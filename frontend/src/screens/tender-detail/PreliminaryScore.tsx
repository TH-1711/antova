import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { postPreliminaryScore } from '@/lib/scoreApi';
import type { Score } from '@/lib/scores';
import { useQuery } from '@/lib/useQuery';

type Props = { tenderId: string; requirements: Requirement[] };

/** Còn câu qua cổng chưa xác nhận thì chấm sơ bộ ngay khi mở gói. Xác nhận hết thì xem bảng hồ sơ. */
export function PreliminaryScore({ tenderId, requirements }: Props) {
  if (!requirements.some((r) => r.guardPassed && !r.confirmed)) return null;
  return <Result tenderId={tenderId} requirements={requirements} />;
}

function Result({ tenderId, requirements }: Props) {
  // Key mang cả nội dung yêu cầu, nên trích lại hay sửa câu thì chấm lại.
  const { data, error, loading, reload } = useQuery(`preliminary|${tenderId}|${JSON.stringify(requirements)}`, (signal) =>
    postPreliminaryScore(tenderId, signal),
  );

  if (error && !loading) {
    return <Alert action={<Button onClick={reload}>Chấm lại</Button>}>Chưa chấm sơ bộ được. {error}</Alert>;
  }
  if (!data || loading) {
    return (
      <p role="status" className="text-muted">
        Đang chấm sơ bộ…
      </p>
    );
  }
  return <Counts score={data} />;
}

/** Không dùng chữ "Đạt" vì chưa ai xác nhận các yêu cầu này. */
function Counts({ score }: { score: Score }) {
  const count = (status: Score['results'][number]['status']) =>
    score.results.filter((r) => r.status === status).length;
  const fatal = score.results.filter((r) => r.status === 'khong_dat' && r.severity === 'gay_loai').length;

  return (
    <div className="rounded-control border-line grid gap-2 border p-4">
      <p className="flex flex-wrap items-center gap-3">
        <Tag tone="warning">Chấm sơ bộ</Tag>
        <span>
          {count('dat')} khớp năng lực · {count('khong_dat')} chưa đáp ứng · {count('chua_ro')} chưa rõ
        </span>
      </p>
      {fatal > 0 && <p className="text-danger font-semibold">{fatal} yêu cầu gây loại có vẻ chưa đáp ứng.</p>}
      <p className="text-muted text-sm">
        Gồm cả yêu cầu bạn chưa xác nhận và không được lưu. Xác nhận yêu cầu để có kết quả chính thức.
      </p>
    </div>
  );
}
