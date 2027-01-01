import { Icon, type IconName } from '@/components/Icon';

const ICONS: Record<string, IconName> = {
  'Phần mềm': 'network',
  'Thiết bị': 'truck',
  'Xây lắp': 'wrench',
  'Dịch vụ': 'users',
};

/** Huy hiệu tròn theo lĩnh vực của gói thầu. */
export function CategoryIcon({ category }: { category: string }) {
  return (
    <span className="bg-wash text-primary grid size-10 shrink-0 place-items-center rounded-full">
      <Icon name={ICONS[category] ?? 'file'} />
    </span>
  );
}
