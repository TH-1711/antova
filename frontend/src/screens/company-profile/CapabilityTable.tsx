import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { DataTable, type Column } from '@/components/DataTable';
import { Tag } from '@/components/Tag';
import { capabilityApi, type Capability } from '@/lib/capabilities';
import { formatDate, formatMoney, isPastDay } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import type { KindInfo } from './kinds';

type Props = {
  kind: KindInfo;
  rows: Capability[];
  onEdit: (row: Capability) => void;
  onRemoved: () => void;
};

function Expiry({ day }: { day: string | null }) {
  if (!day) return 'Không có hạn';
  return (
    <>
      {formatDate(day)} {isPastDay(day) && <Tag tone="danger">Hết hạn</Tag>}
    </>
  );
}

export function CapabilityTable({ kind, rows, onEdit, onRemoved }: Props) {
  const { pending, error, run } = useAction();

  async function remove(id: string) {
    if (await run(() => capabilityApi.remove(id))) onRemoved();
  }

  const columns: Column<Capability>[] = [
    { key: 'name', header: kind.nameLabel, cell: (c) => <span className="font-semibold">{c.name}</span> },
    { key: 'detail', header: 'Mô tả', cell: (c) => c.detail || 'Chưa có mô tả' },
    ...(kind.amountLabel
      ? [
          {
            key: 'amount',
            header: kind.amountLabel,
            align: 'right' as const,
            cell: (c: Capability) => (c.amount === null ? 'Chưa nhập' : formatMoney(c.amount)),
          },
        ]
      : []),
    ...(kind.expiresLabel
      ? [
          {
            key: 'expires',
            align: 'center' as const,
            header: kind.expiresLabel,
            cell: (c: Capability) => <Expiry day={c.expiresOn} />,
          },
        ]
      : []),
    {
      key: 'actions',
      align: 'center' as const,
      header: 'Thao tác',
      cell: (c) => (
        <div className="flex flex-wrap items-start gap-2">
          <Button aria-label={`Sửa ${c.name}`} onClick={() => onEdit(c)}>
            Sửa
          </Button>
          <ConfirmButton
            label={`Xóa ${c.name}`}
            question={`Xóa “${c.name}”? Việc này không hoàn tác được.`}
            busy={pending}
            onConfirm={() => void remove(c.id)}
          >
            Xóa
          </ConfirmButton>
        </div>
      ),
    },
  ];

  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <DataTable caption={kind.label} columns={columns} rows={rows} rowKey={(c) => c.id} />
    </div>
  );
}
