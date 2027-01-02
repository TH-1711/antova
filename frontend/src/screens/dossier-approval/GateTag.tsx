import { Tag } from '@/components/Tag';
import type { GateState } from '@/lib/dossierGates';

const STATES = {
  WAITING: { label: 'Chờ duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã duyệt', tone: 'success' },
  STALE: { label: 'Cần duyệt lại', tone: 'danger' },
} as const;

export function GateTag({ state }: { state: GateState }) {
  const { label, tone } = STATES[state];
  return (
    <div role="status">
      <Tag tone={tone}>{label}</Tag>
    </div>
  );
}
