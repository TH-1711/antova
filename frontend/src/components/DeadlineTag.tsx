import { Tag } from '@/components/Tag';
import { daysLeft, urgencyOf } from '@/lib/format';

const LOOKS = {
  urgent: { tone: 'danger', icon: 'alert', suffix: ' · Gấp' },
  soon: { tone: 'warning', icon: 'clock', suffix: '' },
  later: { tone: 'neutral', icon: 'calendar', suffix: '' },
  closed: { tone: 'neutral', icon: 'x', suffix: '' },
} as const;

/** Số ngày còn lại đến hạn đóng thầu. Gấp và sắp đến hạn có icon riêng. */
export function DeadlineTag({ closingAt }: { closingAt: string }) {
  const { tone, icon, suffix } = LOOKS[urgencyOf(closingAt)];
  return (
    <Tag tone={tone} icon={icon}>
      {daysLeft(closingAt)}
      {suffix}
    </Tag>
  );
}
