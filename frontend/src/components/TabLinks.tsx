import { Icon, type IconName } from './Icon';
import { Link } from 'react-router';

const LOOK = {
  /** Dải tab đứng riêng phía trên các khối nội dung. */
  bar: { nav: 'rounded-panel border-line bg-surface border px-2', list: 'flex overflow-x-auto' },
  /** Dải tab nằm trong đầu một `Panel`. */
  inset: { nav: 'border-line border-b px-2', list: 'flex overflow-x-auto' },
  /** Viên tròn canh giữa, chỉ dùng ở TovaBot. */
  pill: { nav: '', list: 'flex flex-wrap justify-center gap-1' },
} as const;

const TAB = {
  line: 'text-muted hover:bg-canvas aria-[current=page]:text-primary aria-[current=page]:border-primary inline-flex min-h-11 items-center gap-2 border-b-2 border-transparent px-4 font-semibold whitespace-nowrap',
  pill: 'text-muted hover:bg-surface aria-[current=page]:bg-surface aria-[current=page]:text-primary aria-[current=page]:shadow-panel inline-flex min-h-10 items-center gap-2 rounded-full px-4 font-semibold',
};

type Props = {
  label: string;
  variant?: keyof typeof LOOK;
  tabs: readonly { to: string; label: string; active: boolean; icon?: IconName }[];
};

export function TabLinks({ label, tabs, variant = 'bar' }: Props) {
  return (
    <nav aria-label={label} className={`min-w-0 ${LOOK[variant].nav}`}>
      <ul className={LOOK[variant].list}>
        {tabs.map((tab) => (
          <li key={tab.to}>
            <Link
              to={tab.to}
              aria-current={tab.active ? 'page' : undefined}
              className={variant === 'pill' ? TAB.pill : TAB.line}
            >
              {tab.icon && <Icon name={tab.icon} />}
              {tab.label}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
