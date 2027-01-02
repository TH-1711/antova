import { Link, NavLink } from 'react-router';
import tova from '@/assets/tova.webp';
import { Icon, type IconName } from './Icon';

export type NavItem = { group: string; to: string; label: string; icon: IconName; count?: number };

/** Menu thu gọn chỉ áp từ `lg`; trên điện thoại menu luôn hiện đủ chữ. */
type Collapsible = { collapsed: boolean; onPick: () => void };

const hide = (collapsed: boolean) => (collapsed ? 'lg:sr-only' : '');
const center = (collapsed: boolean) => (collapsed ? 'lg:justify-center lg:px-0' : '');

function Count({ value, collapsed }: { value?: number; collapsed: boolean }) {
  if (!value) return null;
  const place = collapsed ? 'lg:absolute lg:top-0.5 lg:right-1' : '';
  return <span className={`text-warning ml-auto text-xs font-semibold tabular-nums ${place}`}>{value}</span>;
}

export function TovaCard({ count, collapsed, onPick }: Collapsible & { count: number }) {
  return (
    <div className="border-line mb-1 border-b pb-3">
      <NavLink
        to="/tovabot"
        onClick={onPick}
        data-tip={collapsed ? 'TovaBot' : undefined}
        className={`rounded-panel bg-banner border-line text-primary hover:border-primary aria-[current=page]:border-primary aria-[current=page]:bg-wash relative flex min-h-14 items-center gap-3 border px-3 font-bold transition-colors ${center(collapsed)}`}
      >
        <img src={tova} alt="" className="size-9 shrink-0 object-contain" />
        <span className={`truncate ${hide(collapsed)}`}>TovaBot</span>
        <Count value={count} collapsed={collapsed} />
      </NavLink>
    </div>
  );
}

export function SideNav({ nav, collapsed, onPick }: Collapsible & { nav: readonly NavItem[] }) {
  return (
    <nav aria-label="Menu chính">
      <ul className="grid grid-cols-[minmax(0,1fr)] gap-0.5">
        {nav.map((item, i) => (
          <li key={item.to}>
            {item.group !== nav[i - 1]?.group && (
              <>
                <p
                  className={`text-muted truncate px-3 pt-4 pb-1.5 text-xs font-bold tracking-wider uppercase ${hide(collapsed)}`}
                >
                  {item.group}
                </p>
                {collapsed && i > 0 && <hr className="border-line my-2 hidden lg:block" />}
              </>
            )}
            <NavLink
              to={item.to}
              onClick={onPick}
              data-tip={collapsed ? item.label : undefined}
              className={`text-muted hover:bg-canvas aria-[current=page]:bg-wash aria-[current=page]:text-primary rounded-control relative flex min-h-10 items-center gap-3 px-3 font-medium transition-colors aria-[current=page]:font-bold ${center(collapsed)}`}
            >
              <Icon name={item.icon} />
              <span className={`truncate ${hide(collapsed)}`}>{item.label}</span>
              <Count value={item.count} collapsed={collapsed} />
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  );
}

type AccountProps = Collapsible & { userName: string; detail: string; onSignOut: () => void };

export function Account({ userName, detail, collapsed, onSignOut, onPick }: AccountProps) {
  const words = userName.trim().split(/\s+/);
  const initial = [words.length > 1 ? words[0] : '', words.at(-1)]
    .map((w) => w?.[0] ?? '')
    .join('')
    .toUpperCase();

  return (
    <div className="border-line mt-auto grid grid-cols-[minmax(0,1fr)] gap-2 border-t pt-3">
      <Link
        to="/profile"
        onClick={onPick}
        data-tip={collapsed ? `${userName} · ${detail}` : undefined}
        className={`hover:text-primary flex min-w-0 items-center gap-3 px-1 ${center(collapsed)}`}
      >
        <span
          aria-hidden="true"
          className="bg-wash text-primary grid size-9 shrink-0 place-items-center rounded-full font-semibold"
        >
          {initial}
        </span>
        <span className={`min-w-0 ${hide(collapsed)}`}>
          <span className="block truncate font-semibold">{userName}</span>
          <span className="text-muted block truncate text-xs">{detail}</span>
        </span>
        <span className="sr-only">Xem hồ sơ của bạn</span>
      </Link>
      <button
        type="button"
        onClick={onSignOut}
        data-tip={collapsed ? 'Đăng xuất' : undefined}
        className={`text-primary hover:bg-canvas rounded-control flex min-h-10 items-center gap-3 px-3 font-semibold ${center(collapsed)}`}
      >
        <Icon name="logout" />
        <span className={`truncate ${hide(collapsed)}`}>Đăng xuất</span>
      </button>
    </div>
  );
}
