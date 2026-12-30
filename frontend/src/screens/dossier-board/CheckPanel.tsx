import { AiModeTag } from '@/components/AiModeTag';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { SourceLink } from '@/components/SourceLink';
import { Tag } from '@/components/Tag';
import type { CheckRow, CheckStatus } from '@/lib/dossiers';
import { readableCondition } from '@/lib/format';
import { consequenceOf } from '@/lib/scores';
import { docNames } from './docs';

const STATUSES = {
  dat: { label: 'Đạt', count: 'Đạt', tone: 'success', icon: 'check' },
  khong_dat: { label: 'Không đạt', count: 'Không đạt', tone: 'danger', icon: 'x' },
  chua_ro: { label: 'Chưa rõ', count: 'Chưa rõ', tone: 'warning', icon: 'help' },
  cho: { label: 'Chờ bạn xác nhận', count: 'Chờ xác nhận', tone: 'neutral', icon: 'clock' },
} as const;

const statusOf = (row: CheckRow): CheckStatus | 'cho' => row.result?.status ?? 'cho';

function reasonCell({ result }: CheckRow) {
  if (!result) return '—';
  return (
    <>
      {result.reason}
      {result.missing_docs.length > 0 && (
        <p className="font-semibold">Thiếu giấy: {docNames(result.missing_docs)}</p>
      )}
    </>
  );
}

const columns = (tenderId: string, sample: boolean): Column<CheckRow>[] => [
  {
    key: 'name',
    header: 'Yêu cầu',
    cell: ({ requirement: r }) => (
      <>
        <p className="font-semibold">{r.name}</p>
        <p>{readableCondition(r.condition)}</p>
        <p className="text-muted text-sm">“{r.quote}”</p>
      </>
    ),
  },
  {
    key: 'company',
    header: sample ? 'Hồ sơ của bạn (mẫu)' : 'Hồ sơ của bạn',
    cell: ({ result }) => result?.company_value ?? '—',
  },
  {
    key: 'status',
    header: 'Kết quả',
    cell: (row) => {
      const { tone, icon, label } = STATUSES[statusOf(row)];
      return (
        <Tag tone={tone} icon={icon}>
          {label}
        </Tag>
      );
    },
  },
  {
    key: 'severity',
    header: 'Nếu không đạt',
    cell: (row) => {
      const { label, fatal } = consequenceOf(row);
      return <Tag tone={fatal ? 'danger' : 'warning'}>{label}</Tag>;
    },
  },
  { key: 'reason', header: 'Lý do', cell: reasonCell },
  {
    key: 'source',
    header: 'Căn cứ HSMT',
    cell: ({ requirement: r }) => (
      <SourceLink to={`/tenders/${tenderId}/requirements?r=${r.id}`}>
        Trang {r.page}
        <span className="sr-only">, {r.name}</span>
      </SourceLink>
    ),
  },
];

type Props = {
  tenderId: string;
  rows: CheckRow[];
  sample: boolean;
  aiMode: 'MOCK' | 'API' | null;
  redoing: boolean;
};

export function CheckPanel({ tenderId, rows, sample, aiMode, redoing }: Props) {
  return (
    <Panel title="Đối chiếu từng yêu cầu" icon="clipboard">
      <div className="grid grid-cols-1 gap-3">
        <ul className="flex flex-wrap gap-2 tabular-nums">
          {(['dat', 'khong_dat', 'chua_ro', 'cho'] as const).map((status) => (
            <li key={status}>
              <Tag tone={STATUSES[status].tone} icon={STATUSES[status].icon}>
                {STATUSES[status].count} {rows.filter((row) => statusOf(row) === status).length}
              </Tag>
            </li>
          ))}
        </ul>
        <AiModeTag mode={aiMode} />
        <p role="status" className="text-warning font-semibold empty:hidden">
          {redoing && 'Đang trích lại, bảng sẽ tự đổi sang bản mới khi AI đọc xong.'}
        </p>
        <DataTable
          caption="Đối chiếu từng yêu cầu"
          columns={columns(tenderId, sample)}
          rows={rows}
          rowKey={(row) => row.requirement.id}
        />
      </div>
    </Panel>
  );
}
