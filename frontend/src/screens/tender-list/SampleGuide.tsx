import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Bid } from '@/lib/bids';
import { dossiersApi } from '@/lib/dossiersApi';
import { SAMPLE_CODE, shouldShowGuide } from '@/lib/sampleRun';
import { useQuery } from '@/lib/useQuery';
import { useSampleRun } from './useSampleRun';

type BidsQuery = { data?: readonly Bid[]; error?: string; reload: () => void };

/** Còn thiếu data nghĩa là đang tải. File của gói mẫu chỉ hỏi khi công ty đã theo gói đó. */
function useGuideData({ data: bids, error, reload }: BidsQuery) {
  const sample = bids?.find((b) => b.tender.code === SAMPLE_CODE);
  const files = useQuery(`sample-files|${sample?.id ?? ''}`, async (signal) =>
    sample ? dossiersApi.files(sample.id, signal) : undefined,
  );
  return {
    visible: bids !== undefined && shouldShowGuide(bids, files.loading ? undefined : files.data),
    loadError: error ?? files.error,
    reload: error ? reload : files.reload,
  };
}

/** Lời mời đi thử trọn luồng bằng dữ liệu mẫu. Đang chạy hoặc vừa lỗi thì giữ khối, dù đã rời trang rồi quay lại. */
export function SampleGuide({ bids }: { bids: BidsQuery }) {
  const { visible, loadError, reload } = useGuideData(bids);
  const run = useSampleRun();

  if (loadError && !run.pending) {
    return (
      <Alert action={<Button onClick={reload}>Tải lại</Button>}>Chưa kiểm tra được dữ liệu mẫu. {loadError}</Alert>
    );
  }
  if (!visible && !run.pending && !run.error) return null;
  return <GuidePanel {...run} />;
}

function GuidePanel({ isAdmin, pending, error, progress, start }: ReturnType<typeof useSampleRun>) {
  return (
    <Panel title="Lần đầu dùng ANTOVA?" action={<Tag tone="warning">Dữ liệu giả</Tag>}>
      <div className="grid justify-items-start gap-3">
        <ol className="max-w-prose list-decimal pl-5">
          <li>Bấm “Dùng dữ liệu mẫu”: ANTOVA nạp HSMT, tham gia gói {SAMPLE_CODE} và tải sẵn 4 file hồ sơ.</li>
          <li>Đọc từng yêu cầu AI trích và xác nhận.</li>
          <li>Soạn hồ sơ và chấm điểm để thấy chỗ còn thiếu.</li>
        </ol>
        <p className="text-muted max-w-prose">
          Bạn không cần chuẩn bị file. Toàn bộ là dữ liệu giả, không có giá trị pháp lý.{' '}
          {isAdmin
            ? 'Nếu công ty chưa có chỉ số năng lực nào, ANTOVA thêm một chỉ số [Mẫu] đã xác nhận.'
            : 'Chỉ số năng lực mẫu chỉ quản trị viên thêm được.'}
        </p>
        {error && <Alert action={<Button onClick={start}>Thử lại</Button>}>{error}</Alert>}
        <Button variant="primary" busy={pending} busyLabel="Đang nạp dữ liệu mẫu…" onClick={start}>
          Dùng dữ liệu mẫu
        </Button>
        {pending && (
          <p role="status" className="text-muted">
            {progress}
          </p>
        )}
      </div>
    </Panel>
  );
}
