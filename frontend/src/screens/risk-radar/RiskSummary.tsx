import { HeroCard } from '@/components/HeroCard';
import { StatusBoard } from '@/components/StatusBoard';
import type { RiskScan, RiskWarning } from '@/lib/risks';

/** Đếm cảnh báo theo mức của lần quét gần nhất đã xong. Chưa quét hoặc không có cảnh báo thì không hiện. */
export function RiskSummary({ scan }: { scan?: RiskScan }) {
  if (!scan || scan.warnings.length === 0) return null;
  const { warnings } = scan;
  const count = (severity: RiskWarning['severity']) => warnings.filter((w) => w.severity === severity).length;
  return (
    <StatusBoard
      title="Mức độ rủi ro"
      icon="radar"
      items={[
        { label: 'cao', count: count('HIGH'), tone: 'danger' },
        { label: 'trung bình', count: count('MEDIUM'), tone: 'warning' },
        { label: 'thấp', count: count('LOW'), tone: 'neutral' },
      ]}
      hero={<HeroCard label="Điểm trùng với ca trượt cũ" value={String(warnings.length)} />}
    />
  );
}
