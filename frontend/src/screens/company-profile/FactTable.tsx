import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { DataTable, type Column } from '@/components/DataTable';
import { DownloadButton } from '@/components/DownloadButton';
import { Tag } from '@/components/Tag';
import { capabilityApi, factApi, fileApi, metricOf, type Fact } from '@/lib/capabilities';
import { formatDate, formatMoney, isPastDay } from '@/lib/format';
import { useAction } from '@/lib/useAction';

const count = new Intl.NumberFormat('vi-VN');

function formatValue({ value, unit }: Fact) {
  if (value === null) return 'Chưa nhập';
  if (unit === 'VND') return formatMoney(value);
  return `${count.format(value)} ${unit ?? ''}`.trim();
}

function Status({ fact }: { fact: Fact }) {
  return (
    <div className="flex flex-wrap gap-1">
      {fact.confirmed ? <Tag tone="success">Đã xác nhận</Tag> : <Tag tone="warning">Chưa xác nhận</Tag>}
      {fact.expiresOn && isPastDay(fact.expiresOn) && <Tag tone="danger">Hết hạn</Tag>}
      {!metricOf(fact.field) && <Tag>Bộ chấm không dùng</Tag>}
      {fact.missingDocs.length > 0 && <Tag tone="warning">Còn thiếu giấy tờ</Tag>}
    </div>
  );
}

function EvidenceList({ fact }: { fact: Fact }) {
  if (fact.evidence.length === 0) return 'Chưa có minh chứng';
  return (
    <ul className="grid gap-1">
      {fact.evidence.map((e) => (
        <li key={`${e.fileId}-${e.page}`}>
          <DownloadButton
            fileName={e.file}
            label={`${e.file}, trang ${e.page}`}
            load={() => fileApi.content(e.fileId)}
          />
        </li>
      ))}
    </ul>
  );
}

const COLUMNS: Column<Fact>[] = [
  {
    key: 'metric',
    header: 'Chỉ số',
    cell: (f) => (
      <>
        <p className="font-semibold">{metricOf(f.field)?.label ?? f.field}</p>
        <p className="text-muted text-sm">{f.name}</p>
      </>
    ),
  },
  { key: 'value', header: 'Giá trị', align: 'right', cell: formatValue },
  { key: 'evidence', header: 'Minh chứng', cell: (f) => <EvidenceList fact={f} /> },
  { key: 'expires', header: 'Hiệu lực đến', cell: (f) => (f.expiresOn ? formatDate(f.expiresOn) : 'Không có hạn') },
  { key: 'status', header: 'Trạng thái', cell: (f) => <Status fact={f} /> },
];

type Props = { rows: Fact[]; onEdit: (row: Fact) => void; onChanged: () => void };

export function FactTable({ rows, onEdit, onChanged }: Props) {
  const { pending, error, run } = useAction();

  async function act(action: () => Promise<unknown>) {
    if (await run(action)) onChanged();
  }

  const actions: Column<Fact> = {
    key: 'actions',
    header: 'Thao tác',
    cell: (f) => (
      <div className="flex flex-wrap items-start gap-2">
        {!f.confirmed && (
          <Button aria-label={`Xác nhận chỉ số ${f.name}`} disabled={pending} onClick={() => void act(() => factApi.confirm(f.id))}>
            Xác nhận
          </Button>
        )}
        <Button aria-label={`Sửa ${f.name}`} onClick={() => onEdit(f)}>
          Sửa
        </Button>
        <ConfirmButton
          label={`Xóa ${f.name}`}
          question={`Xóa “${f.name}”? Việc này không hoàn tác được.`}
          busy={pending}
          onConfirm={() => void act(() => capabilityApi.remove(f.id))}
        >
          Xóa
        </ConfirmButton>
      </div>
    ),
  };

  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <DataTable caption="Chỉ số chấm hồ sơ" columns={[...COLUMNS, actions]} rows={rows} rowKey={(f) => f.id} />
    </div>
  );
}
