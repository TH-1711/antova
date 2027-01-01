import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ScanResult } from '@/components/ScanResult';
import { riskApi } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';

/** Danh sách lần quét không kèm phần giải thích, nên đọc riêng lần quét đã xong. */
export function ScanDetail({ scanId, tenderId }: { scanId: string; tenderId: string }) {
  const { data, error, reload } = useQuery(scanId, (signal) => riskApi.scan(scanId, signal));
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải cảnh báo…
      </p>
    );
  }
  return (
    <>
      <ScanResult scan={data} tenderId={tenderId} />
      {data.warnings.length > 0 && (
        <p className="text-muted text-sm">
          Chưa phân tích điểm giống, điểm khác và trang tương ứng trong hồ sơ của bạn.
        </p>
      )}
    </>
  );
}
