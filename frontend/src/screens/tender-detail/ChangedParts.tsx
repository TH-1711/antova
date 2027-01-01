import { Tag } from '@/components/Tag';
import type { DocumentChange, Extraction } from '@/lib/api';

const STATUS: Record<DocumentChange['status'], string> = {
  ADDED: 'Mới',
  CHANGED: 'Đã sửa',
  REMOVED: 'Đã bỏ',
};

/** Mục HSMT khác bản trích trước. Chỉ những mục này được AI đọc lại. */
export function ChangedParts({ latest }: { latest?: Extraction }) {
  const changes = latest?.status === 'DONE' ? latest.changes : null;
  if (!changes) return null;
  if (changes.length === 0) {
    return <p className="text-muted">HSMT không đổi so với lần trích trước. Giữ nguyên yêu cầu và xác nhận.</p>;
  }
  return (
    <div className="rounded-control border-line bg-wash grid gap-2 border p-4">
      <strong>HSMT sửa đổi: {changes.length} mục khác bản trước, các mục còn lại giữ nguyên xác nhận</strong>
      <ul className="grid max-h-60 gap-1 overflow-y-auto">
        {changes.map((c, i) => (
          <li key={i} className="flex flex-wrap items-center gap-2">
            <Tag tone={c.status === 'REMOVED' ? 'danger' : 'warning'}>{STATUS[c.status]}</Tag>
            <span className="text-muted text-sm">Trang {c.page}</span>
            <span>{c.label}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}
