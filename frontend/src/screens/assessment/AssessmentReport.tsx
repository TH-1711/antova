import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import type { CheckRow } from '@/lib/dossiers';
import { useScore } from '@/lib/useScore';
import { LossMatches } from './LossMatches';

const VERDICTS = {
  met: { label: 'Đáp ứng', tone: 'success', color: 'text-success' },
  unmet: { label: 'Chưa đáp ứng', tone: 'danger', color: 'text-danger' },
  missing: { label: 'Thiếu dữ liệu', tone: 'warning', color: 'text-warning' },
  verify: { label: 'Cần xác minh', tone: 'neutral', color: 'text-ink' },
} as const;

type Verdict = keyof typeof VERDICTS;

function verdictOf({ result }: CheckRow): Verdict {
  if (result?.status === 'dat') return 'met';
  if (result?.status === 'khong_dat') return 'unmet';
  return result && result.missing_docs.length > 0 ? 'missing' : 'verify';
}

const COLUMNS: Column<CheckRow>[] = [
  { key: 'name', header: 'Tiêu chí', cell: (r) => <span className="font-semibold">{r.requirement.name}</span> },
  {
    key: 'asked',
    header: 'HSMT yêu cầu',
    cell: ({ requirement }) => (
      <>
        {requirement.condition}
        <span className="text-muted block text-xs">Trang {requirement.page}</span>
      </>
    ),
  },
  {
    key: 'verdict',
    align: 'center',
    header: 'Đánh giá',
    cell: (r) => (
      <>
        <Tag tone={VERDICTS[verdictOf(r)].tone}>{VERDICTS[verdictOf(r)].label}</Tag>
        <span className="text-muted mt-1 block text-xs">{r.result?.reason ?? 'Yêu cầu chưa được xác nhận'}</span>
      </>
    ),
  },
];

function Counts({ rows }: { rows: CheckRow[] }) {
  return (
    <ul className="grid grid-cols-2 gap-3 lg:grid-cols-4">
      {(Object.keys(VERDICTS) as Verdict[]).map((v) => (
        <li key={v} className="rounded-panel border-line bg-surface flex items-baseline gap-2 border px-4 py-2">
          <span className={`text-2xl font-semibold tabular-nums ${VERDICTS[v].color}`}>
            {rows.filter((r) => verdictOf(r) === v).length}
          </span>
          <span className="text-muted">{VERDICTS[v].label}</span>
        </li>
      ))}
    </ul>
  );
}

/** Tóm tắt ghép từ bảng, không phải nhận định do AI viết. */
function Summary({ rows }: { rows: CheckRow[] }) {
  const open = rows.filter((r) => verdictOf(r) !== 'met').map((r) => r.requirement.name);
  return (
    <Panel title="Tóm tắt">
      <p>
        {rows.length - open.length}/{rows.length} tiêu chí đáp ứng.
        {open.length > 0 && ` Cần xem lại trước khi quyết định: ${open.join(', ')}.`}
      </p>
      <p className="text-muted">Tóm tắt này không thay thế quyết định của Manager.</p>
    </Panel>
  );
}

export function AssessmentReport({ tenderId, requirements }: { tenderId: string; requirements: Requirement[] }) {
  const { grade, error, reload } = useScore(tenderId, requirements);
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!grade) return <p role="status">Đang đối chiếu với năng lực công ty…</p>;
  return (
    <>
      <Counts rows={grade.rows} />
      <LossMatches tenderId={tenderId} rows={grade.rows} />
      <Panel title="Kết quả đối chiếu năng lực">
        <DataTable caption="Đối chiếu năng lực" columns={COLUMNS} rows={grade.rows} rowKey={(r) => r.requirement.id} />
      </Panel>
      <Summary rows={grade.rows} />
    </>
  );
}
