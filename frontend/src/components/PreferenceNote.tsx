import { signed, type Preference } from '@/lib/preferences';

/** Hai lý do ngược nhau có thể bù hết cho nhau, khi đó điểm là 0. */
function toneOf(points: number) {
  if (points === 0) return '';
  return points > 0 ? 'text-success' : 'text-warning';
}

/** Vì sao gói được xếp cao hay thấp hơn theo các lựa chọn trước của công ty. Không có gì để nói thì không hiện. */
export function PreferenceNote({ preference }: { preference?: Preference }) {
  if (!preference || preference.reasons.length === 0) return null;
  const { points, reasons } = preference;
  return (
    <p className="text-muted text-xs">
      <span className={`font-semibold ${toneOf(points)}`}>{signed(points)} điểm: </span>
      {reasons.join(', ')}
    </p>
  );
}
