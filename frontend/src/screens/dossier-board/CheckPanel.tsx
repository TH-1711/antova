import { Link } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { CheckRow, CheckStatus } from '@/lib/dossiers';

const STATUSES = {
  dat: { label: 'Đạt', count: 'Đạt', tone: 'success' },
  khong_dat: { label: 'Không đạt', count: 'Không đạt', tone: 'danger' },
  chua_ro: { label: 'Chưa rõ', count: 'Chưa rõ', tone: 'warning' },
  cho: { label: 'Chờ bạn xác nhận', count: 'Chờ xác nhận', tone: 'neutral' },
} as const;

const DOCS: Record<string, string> = {
  bien_ban_nghiem_thu: 'Biên bản nghiệm thu',
  giay_to_chung_minh: 'Giấy tờ chứng minh',
};

const statusOf = (row: CheckRow): CheckStatus | 'cho' => row.result?.status ?? 'cho';

function reasonCell({ result }: CheckRow) {
  if (!result) return '—';
  return (
    <>
      {result.reason}
      {result.missing_docs.length > 0 && (
        <p className="font-semibold">Thiếu giấy: {result.missing_docs.map((d) => DOCS[d] ?? d).join(', ')}</p>
      )}
    </>
  );
}

const columns = (tenderId: string): Column<CheckRow>[] => [
  {
    key: 'name',
    header: 'Yêu cầu',
    cell: ({ requirement: r }) => (
      <>
        <p className="font-semibold">{r.name}</p>
        <p>{r.condition}</p>
        <p className="text-muted text-sm">“{r.quote}”</p>
      </>
    ),
  },
  { key: 'company', header: 'Hồ sơ của bạn (mẫu)', cell: ({ result }) => result?.company_value ?? '—' },
  {
    key: 'status',
    header: 'Kết quả',
    cell: (row) => <Tag tone={STATUSES[statusOf(row)].tone}>{STATUSES[statusOf(row)].label}</Tag>,
  },
  {
    key: 'severity',
    header: 'Hậu quả',
    cell: ({ requirement: r }) => <Tag tone={r.severity === 'Gây loại' ? 'danger' : 'warning'}>{r.severity}</Tag>,
  },
  { key: 'reason', header: 'Lý do', cell: reasonCell },
  {
    key: 'source',
    header: 'Căn cứ HSMT',
    cell: ({ requirement: r }) => (
      <Link
        to={`/tenders/${tenderId}/requirements?r=${r.id}`}
        className="text-primary inline-flex min-h-11 min-w-11 items-center font-semibold whitespace-nowrap underline"
      >
        Trang {r.page}
        <span className="sr-only">, {r.name}</span>
      </Link>
    ),
  },
];

type Props = { tenderId: string; rows: CheckRow[]; aiMode: 'MOCK' | 'API' | null; redoing: boolean };

export function CheckPanel({ tenderId, rows, aiMode, redoing }: Props) {
  return (
    <Panel title="Kết quả từng phép kiểm">
      <div className="grid grid-cols-1 gap-3">
        <ul className="flex flex-wrap gap-2 tabular-nums">
          {(['dat', 'khong_dat', 'chua_ro', 'cho'] as const).map((status) => (
            <li key={status}>
              <Tag tone={STATUSES[status].tone}>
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
          caption="Kết quả từng phép kiểm"
          columns={columns(tenderId)}
          rows={rows}
          rowKey={(row) => row.requirement.id}
        />
      </div>
    </Panel>
  );
}
