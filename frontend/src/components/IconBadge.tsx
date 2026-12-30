import { Icon, type IconName } from '@/components/Icon';

const TONES = {
  primary: 'bg-wash text-primary',
  surface: 'bg-surface text-primary',
  success: 'bg-success/10 text-success',
  warning: 'bg-warning/10 text-warning',
  danger: 'bg-danger/10 text-danger',
};

export type BadgeTone = keyof typeof TONES;

/** Icon trong ô vuông 44px, đứng cạnh tiêu đề hoặc đầu dòng. */
export function IconBadge({ name, tone = 'primary' }: { name: IconName; tone?: BadgeTone }) {
  return (
    <span className={`rounded-control grid size-11 shrink-0 place-items-center ${TONES[tone]}`}>
      <Icon name={name} />
    </span>
  );
}
