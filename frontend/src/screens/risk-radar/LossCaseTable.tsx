import { Alert } from '@/components/Alert';
import { ConfirmButton } from '@/components/ConfirmButton';
import { DataTable, type Column } from '@/components/DataTable';
import { Tag } from '@/components/Tag';
import { riskApi, type LossCase } from '@/lib/risks';
import { useAction } from '@/lib/useAction';

const COLUMNS: Column<LossCase>[] = [
  { key: 'title', header: 'Ca trượt', cell: (c) => <span className="font-semibold">{c.title}</span> },
  { key: 'category', header: 'Lĩnh vực', cell: (c) => c.category },
  { key: 'reason', header: 'Lý do trượt', cell: (c) => c.reason },
  { key: 'lesson', header: 'Bài học', cell: (c) => c.lesson },
];

export function LossCaseTable({ rows, onRemoved }: { rows: LossCase[]; onRemoved: () => void }) {
  const { pending, error, run } = useAction();

  async function remove(id: string) {
    if (await run(() => riskApi.removeLossCase(id))) onRemoved();
  }

  const columns: Column<LossCase>[] = [
    ...COLUMNS,
    {
      key: 'actions',
      header: 'Thao tác',
      cell: (c) =>
        c.shared ? (
          <Tag>Dùng chung</Tag>
        ) : (
          <ConfirmButton
            label={`Xóa ${c.title}`}
            question={`Xóa “${c.title}”? Các cảnh báo đã có vẫn được giữ.`}
            busy={pending}
            onConfirm={() => void remove(c.id)}
          >
            Xóa
          </ConfirmButton>
        ),
    },
  ];

  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <DataTable caption="Ca trượt thầu cũ" columns={columns} rows={rows} rowKey={(c) => c.id} />
    </div>
  );
}
