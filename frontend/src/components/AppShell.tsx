import { useState, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router';
import logo from '@/assets/antova-on-light.svg';
import { Button } from '@/components/Button';
import { Icon, type IconName } from '@/components/Icon';

type Props = {
  nav: readonly { group: string; to: string; label: string; icon: IconName }[];
  userName: string;
  companyName: string;
  onSignOut: () => void;
  children: ReactNode;
};

function MainNav({ nav, onPick }: { nav: Props['nav']; onPick: () => void }) {
  return (
    <nav aria-label="Menu chính">
      <ul className="grid gap-1">
        {nav.map((item, i) => (
          <li key={item.to}>
            {item.group !== nav[i - 1]?.group && (
              <p className="text-muted px-3 pt-3 pb-1 text-xs font-semibold tracking-wide uppercase">{item.group}</p>
            )}
            <NavLink
              to={item.to}
              onClick={onPick}
              className="text-ink hover:bg-surface aria-[current=page]:bg-wash aria-[current=page]:text-primary rounded-control flex min-h-10 items-center gap-3 px-3 font-medium transition-colors"
            >
              <Icon name={item.icon} />
              {item.label}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  );
}

type AccountProps = Pick<Props, 'userName' | 'onSignOut'> & { onPick: () => void };

/** Người đang đăng nhập. Chữ trong vòng tròn là chữ đầu của tên gọi (từ cuối trong họ tên). */
function Account({ userName, onSignOut, onPick }: AccountProps) {
  const initial = userName.trim().split(/\s+/).at(-1)?.[0]?.toUpperCase();
  return (
    <div className="rounded-panel border-line bg-surface mt-auto grid gap-3 border p-3">
      <Link to="/profile" onClick={onPick} className="hover:text-primary flex min-w-0 items-center gap-3">
        <span
          aria-hidden="true"
          className="bg-navy text-surface grid size-9 shrink-0 place-items-center rounded-full font-semibold"
        >
          {initial}
        </span>
        <span className="truncate font-semibold">{userName}</span>
        <span className="sr-only">Xem hồ sơ của bạn</span>
      </Link>
      <Button onClick={onSignOut}>
        <Icon name="logout" />
        Đăng xuất
      </Button>
    </div>
  );
}

export function AppShell({ nav, userName, companyName, onSignOut, children }: Props) {
  const [open, setOpen] = useState(false);
  return (
    <div className="mx-auto grid min-h-dvh max-w-[96rem] grid-cols-[minmax(0,1fr)] content-start gap-4 p-3 lg:grid-cols-[15rem_minmax(0,1fr)] lg:p-4">
      <a
        href="#content"
        className="bg-surface text-primary sr-only z-10 rounded-full px-4 py-3 font-semibold focus:not-sr-only focus:absolute"
      >
        Đến nội dung chính
      </a>
      <div className="flex min-w-0 flex-col gap-4 lg:sticky lg:top-4 lg:h-[calc(100dvh-2rem)] lg:overflow-y-auto">
        <div className="flex items-center justify-between gap-3 px-2 py-1">
          <img src={logo} alt="ANTOVA" className="h-9" />
          <Button className="lg:hidden" aria-expanded={open} aria-controls="menu" onClick={() => setOpen(!open)}>
            <Icon name="menu" />
            Menu
          </Button>
        </div>
        <div id="menu" className={`${open ? 'flex' : 'hidden'} grow flex-col gap-4 lg:flex`}>
          <p className="rounded-panel border-line bg-surface flex min-w-0 items-center gap-3 border p-3 font-semibold">
            <span className="text-primary">
              <Icon name="building" />
            </span>
            <span className="min-w-0 wrap-break-word">{companyName}</span>
          </p>
          <MainNav nav={nav} onPick={() => setOpen(false)} />
          <Account userName={userName} onSignOut={onSignOut} onPick={() => setOpen(false)} />
        </div>
      </div>
      <main id="content" tabIndex={-1} className="min-w-0 lg:pt-1">
        <div className="grid grid-cols-[minmax(0,1fr)] gap-4">{children}</div>
      </main>
    </div>
  );
}
