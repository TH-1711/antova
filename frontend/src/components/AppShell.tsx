import { useState, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router';
import logo from '@/assets/antova-on-light.svg';
import { Button } from '@/components/Button';
import { Icon, type IconName } from '@/components/Icon';

type Props = {
  nav: readonly { to: string; label: string; icon: IconName }[];
  userName: string;
  companyName: string;
  onSignOut: () => void;
  children: ReactNode;
};

export function AppShell({ nav, userName, companyName, onSignOut, children }: Props) {
  const [open, setOpen] = useState(false);
  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[16rem_1fr]">
      <a
        href="#content"
        className="bg-surface text-primary rounded-control sr-only z-10 px-4 py-3 font-semibold focus:not-sr-only focus:absolute"
      >
        Đến nội dung chính
      </a>
      <div className="border-line bg-surface border-b p-4 lg:sticky lg:top-0 lg:flex lg:h-dvh lg:flex-col lg:overflow-y-auto lg:border-r lg:border-b-0">
        <div className="flex items-center justify-between lg:mb-6">
          <img src={logo} alt="ANTOVA" className="h-8" />
          <Button className="lg:hidden" aria-expanded={open} aria-controls="menu" onClick={() => setOpen(!open)}>
            <Icon name="menu" />
            Menu
          </Button>
        </div>
        <div id="menu" className={`${open ? 'flex' : 'hidden'} mt-4 flex-1 flex-col gap-6 lg:mt-0 lg:flex`}>
          <nav aria-label="Menu chính">
            <ul className="grid gap-1">
              {nav.map((item) => (
                <li key={item.to}>
                  <NavLink
                    to={item.to}
                    onClick={() => setOpen(false)}
                    className="rounded-control text-muted hover:bg-canvas aria-[current=page]:bg-wash aria-[current=page]:text-primary flex min-h-11 items-center gap-3 px-3 font-semibold"
                  >
                    <Icon name={item.icon} />
                    {item.label}
                  </NavLink>
                </li>
              ))}
            </ul>
          </nav>
          <div className="border-line mt-auto grid gap-3 border-t pt-4">
            <Link
              to="/profile"
              onClick={() => setOpen(false)}
              className="rounded-control hover:bg-canvas block min-h-11 min-w-0 px-3 py-1"
            >
              <span className="block truncate font-semibold">{userName}</span>
              <span className="text-muted block truncate text-sm">{companyName}</span>
              <span className="sr-only">Xem hồ sơ của bạn</span>
            </Link>
            <Button onClick={onSignOut}>
              <Icon name="logout" />
              Đăng xuất
            </Button>
          </div>
        </div>
      </div>
      <main id="content" tabIndex={-1} className="mx-auto w-full max-w-6xl min-w-0 p-4 sm:p-8">
        <div className="grid gap-6">{children}</div>
      </main>
    </div>
  );
}
