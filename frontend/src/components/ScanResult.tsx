import { AiModeTag } from '@/components/AiModeTag';
import { EmptyState } from '@/components/EmptyState';
import { RiskCards } from '@/components/RiskCards';
import { formatDateTime } from '@/lib/format';
import type { RiskScan } from '@/lib/risks';

/** Kết quả một lần quét rủi ro. Ghi giờ quét, vì HSMT và bản nháp có thể đã đổi sau đó. */
export function ScanResult({ scan, tenderId }: { scan: RiskScan; tenderId?: string }) {
  return (
    <div className="grid gap-3">
      <AiModeTag mode={scan.aiMode} />
      <p className="text-muted text-sm">Quét lúc {formatDateTime(scan.createdAt)}</p>
      {scan.warnings.length === 0 ? (
        <EmptyState
          title="Không thấy điểm trùng với ca trượt cũ"
          description="Kết quả này chỉ dựa trên các ca đã có. Bạn vẫn cần tự kiểm tra hồ sơ trước khi nộp."
        />
      ) : (
        <RiskCards warnings={scan.warnings} tenderId={tenderId} />
      )}
    </div>
  );
}
