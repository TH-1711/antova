import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { CheckRow } from '@/lib/dossiers';
import { causeLabel, matchRows, type MatchRow } from '@/lib/lossReasons';
import { riskApi } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';

const LEVELS = {
  REPEATING: { label: 'Đang lặp lại', tone: 'danger' },
  ASK: { label: 'Chưa đủ dữ liệu', tone: 'warning' },
  REMIND: { label: 'Nhắc lại', tone: 'neutral' },
} as const;

/** Ngưỡng hiện ở đây là của gói đang xét. Số của gói cũ chỉ nằm trong lý do trượt. */
function MatchItem({ item: { match, row, level } }: { item: MatchRow }) {
  const { lossCase } = match;
  const { requirement, result } = row;
  return (
    <li className="grid gap-2 py-3">
      <div className="flex flex-wrap items-center gap-2">
        <Tag tone={LEVELS[level].tone}>{LEVELS[level].label}</Tag>
        <p className="min-w-0 font-semibold wrap-anywhere">{requirement.name}</p>
      </div>
      <dl className="grid gap-3 md:grid-cols-3">
        <div className="min-w-0">
          <dt className="text-muted text-sm">Gói này đòi, trang {requirement.page}</dt>
          <dd className="wrap-anywhere">{requirement.condition}</dd>
          {level !== 'REMIND' && (
            <dd className="text-muted text-sm wrap-anywhere">{result?.reason ?? 'Yêu cầu chưa được xác nhận'}</dd>
          )}
        </div>
        <div className="min-w-0">
          <dt className="text-muted text-sm">
            Lần trước{lossCase.cause ? `: ${causeLabel(lossCase.cause).toLowerCase()}` : ''}
          </dt>
          <dd className="wrap-anywhere">{lossCase.reason}</dd>
          <dd className="text-muted text-sm wrap-anywhere">{lossCase.title}</dd>
          {lossCase.requirement?.scoredAs === 'dat' && (
            <dd className="text-warning text-sm">Ca này từng được chấm đạt mà vẫn trượt.</dd>
          )}
        </div>
        <div className="min-w-0">
          <dt className="text-muted text-sm">Cách né</dt>
          <dd className="wrap-anywhere">{lossCase.lesson}</dd>
        </div>
      </dl>
    </li>
  );
}

function MatchList({ label, items }: { label: string; items: MatchRow[] }) {
  return (
    <ul aria-label={label} className="divide-line grid divide-y">
      {items.map((item) => (
        <MatchItem key={item.match.lossCase.id} item={item} />
      ))}
    </ul>
  );
}

/** Ca trượt cũ liên quan tới yêu cầu của gói này. Không có ca nào thì không hiện khối. */
export function LossMatches({ tenderId, rows }: { tenderId: string; rows: CheckRow[] }) {
  // Trích lại HSMT thì yêu cầu có mã mới, nên phải hỏi lại.
  const key = `loss-matches|${tenderId}|${rows.map((r) => r.requirement.id).join()}`;
  const { data, error, reload } = useQuery(key, (signal) => riskApi.matches(tenderId, signal));
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return <p role="status">Đang so với các ca trượt cũ…</p>;
  const items = matchRows(data, rows);
  if (items.length === 0) return null;
  const urgent = items.filter((i) => i.level !== 'REMIND');
  const reminders = items.filter((i) => i.level === 'REMIND');
  return (
    <Panel title="Bài học từ ca trượt cũ" icon="alert" tone={urgent.length > 0 ? 'danger' : 'primary'}>
      {urgent.length > 0 && <MatchList label="Ca cần xem trước khi quyết định" items={urgent} />}
      {reminders.length > 0 && (
        <details open={urgent.length === 0}>
          <summary className="text-primary min-h-11 cursor-pointer py-2 font-semibold">
            {reminders.length} ca cũ cùng loại yêu cầu
          </summary>
          <MatchList label="Ca cũ cùng loại yêu cầu" items={reminders} />
        </details>
      )}
    </Panel>
  );
}
