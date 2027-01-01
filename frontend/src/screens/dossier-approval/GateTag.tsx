import { Tag } from '@/components/Tag';
import type { GateState } from '@/lib/approvalRules';

const TONES = { WAITING: 'warning', APPROVED: 'success', STALE: 'danger' } as const;

type Props = { state: GateState; labels?: Record<GateState, string> };

const APPROVAL_LABELS: Record<GateState, string> = {
  WAITING: 'Chờ bạn duyệt',
  APPROVED: 'Đã duyệt thử',
  STALE: 'Hết hiệu lực',
};

export function GateTag({ state, labels = APPROVAL_LABELS }: Props) {
  return (
    <div role="status">
      <Tag tone={TONES[state]}>{labels[state]}</Tag>
    </div>
  );
}
