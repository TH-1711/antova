import { Link } from 'react-router';

type Props = {
  label: string;
  tabs: readonly { to: string; label: string; active: boolean }[];
};

/** Chuyển nhóm dữ liệu trong cùng một screen. Nhóm đang mở nằm trên URL nên đây là liên kết, không phải nút. */
export function TabLinks({ label, tabs }: Props) {
  return (
    <nav aria-label={label}>
      <ul className="rounded-panel border-line bg-surface inline-flex max-w-full flex-wrap gap-1 border p-1">
        {tabs.map((tab) => (
          <li key={tab.to}>
            <Link
              to={tab.to}
              aria-current={tab.active ? 'page' : undefined}
              className="text-muted hover:bg-canvas aria-[current=page]:bg-wash aria-[current=page]:text-primary rounded-control inline-flex min-h-10 items-center px-4 font-semibold"
            >
              {tab.label}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
