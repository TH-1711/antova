import { Icon, type IconName } from '@/components/Icon';

/** Màu theo mã phòng. Phòng tự thêm dùng màu chung của app. */
const TONES: Record<string, string> = {
  LEGAL: 'bg-dept-legal/10 text-dept-legal',
  FINANCE: 'bg-dept-finance/10 text-dept-finance',
  SALES: 'bg-dept-sales/10 text-dept-sales',
  PURCHASING: 'bg-dept-purchasing/10 text-dept-purchasing',
  HR: 'bg-dept-hr/10 text-dept-hr',
  WAREHOUSE: 'bg-dept-warehouse/10 text-dept-warehouse',
  TECHNICAL: 'bg-dept-technical/10 text-dept-technical',
  PROJECT: 'bg-dept-project/10 text-dept-project',
};

const SIZES = { md: 'size-10', lg: 'size-16 [&>svg]:size-8' };

type Props = { code: string; icon: IconName; size?: keyof typeof SIZES };

/** Icon của phòng trong ô vuông tô màu phòng. Luôn đi kèm tên phòng, không đứng một mình. */
export function DeptIcon({ code, icon, size = 'md' }: Props) {
  return (
    <span
      className={`rounded-panel inline-flex shrink-0 items-center justify-center ${SIZES[size]} ${TONES[code] ?? 'bg-wash text-primary'}`}
    >
      <Icon name={icon} />
    </span>
  );
}
