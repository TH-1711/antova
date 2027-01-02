import { DataTable, type Column } from '@/components/DataTable';
import type { DossierLock } from '@/lib/approvalsApi';
import { formatDateTime } from '@/lib/format';

const COLUMNS: readonly Column<DossierLock>[] = [
  { key: 'version', align: 'center', header: 'Phiên bản', cell: (l) => l.version },
  { key: 'locked', align: 'center', header: 'Khóa lúc', cell: (l) => formatDateTime(l.lockedAt) },
  {
    key: 'unlocked',
    align: 'center',
    header: 'Mở lúc',
    cell: (l) => (l.unlockedAt ? formatDateTime(l.unlockedAt) : 'Đang khóa'),
  },
  { key: 'reason', header: 'Lý do mở', cell: (l) => l.unlockReason ?? '' },
];

/** Chưa khóa lần nào thì không hiện gì. */
export function LockHistory({ locks }: { locks: DossierLock[] }) {
  if (locks.length === 0) return null;
  return (
    <div className="border-line grid gap-2 border-t pt-3">
      <h3 className="text-base font-semibold">Lịch sử khóa</h3>
      <DataTable caption="Lịch sử khóa" columns={COLUMNS} rows={locks} rowKey={(l) => l.id} />
    </div>
  );
}
