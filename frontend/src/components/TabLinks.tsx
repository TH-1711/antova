import { Link } from 'react-router';

type Props = {
  label: string;
  tabs: readonly { to: string; label: string; active: boolean }[];
};

/** Chuyển nhóm dữ liệu trong cùng một screen. Nhóm đang mở nằm trên URL nên đây là liên kết, không phải nút. */
export function TabLinks({ label, tabs }: Props) {
  return (
    <nav aria-label={label}>
      <ul className="flex flex-wrap gap-2">
        {tabs.map((tab) => (
          <li key={tab.to}>
            <Link
              to={tab.to}
              aria-current={tab.active ? 'page' : undefined}
              className="bg-surface text-ink hover:bg-wash aria-[current=page]:bg-primary aria-[current=page]:text-surface inline-flex min-h-11 items-center rounded-full px-4 font-medium transition-colors"
            >
              {tab.label}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
