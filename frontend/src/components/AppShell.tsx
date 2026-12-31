import { useState, type ReactNode } from 'react';
import { NavLink } from 'react-router';
import { Brand } from '@/components/Brand';
import { Button } from '@/components/Button';
import { Icon, type IconName } from '@/components/Icon';

type Nav = readonly { to: string; label: string; icon: IconName }[];

type Props = {
  nav: Nav;
  userName: string;
  companyName: string;
  onSignOut: () => void;
  children: ReactNode;
};

/** Menu chính dạng viên thuốc xếp dọc, có icon. */
function MainNav({ nav, onPick }: { nav: Nav; onPick: () => void }) {
  return (
    <nav aria-label="Menu chính">
      <ul className="grid gap-2">
        {nav.map((item) => (
          <li key={item.to}>
            <NavLink
              to={item.to}
              onClick={onPick}
              className="bg-surface text-ink hover:bg-wash aria-[current=page]:bg-primary aria-[current=page]:text-surface flex min-h-11 items-center gap-3 rounded-full px-4 font-medium transition-colors"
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

export function AppShell({ nav, userName, companyName, onSignOut, children }: Props) {
  const [open, setOpen] = useState(false);
  return (
    <div className="mx-auto min-h-dvh w-full max-w-[84rem] lg:grid lg:grid-cols-[16rem_minmax(0,1fr)]">
      <a
        href="#content"
        className="bg-surface text-primary rounded-control sr-only z-10 px-4 py-3 font-semibold focus:not-sr-only focus:absolute"
      >
        Đến nội dung chính
      </a>
      <header className="flex flex-wrap items-center gap-3 p-4 sm:px-6 lg:sticky lg:top-0 lg:h-dvh lg:flex-col lg:flex-nowrap lg:items-stretch lg:gap-4 lg:overflow-y-auto lg:pr-0">
        <div className="mr-auto lg:mr-0 lg:self-start">
          <Brand />
        </div>
        <div className="lg:hidden">
          <Button aria-expanded={open} aria-controls="menu" onClick={() => setOpen(!open)}>
            <Icon name="menu" />
            Menu
          </Button>
        </div>
        <div id="menu" className={`${open ? 'grid' : 'hidden'} w-full gap-3 lg:flex lg:flex-1 lg:flex-col lg:justify-between`}>
          <MainNav nav={nav} onPick={() => setOpen(false)} />
          <div className="bg-surface rounded-panel flex min-w-0 items-center justify-between gap-3 py-1 pr-1 pl-4 lg:grid lg:p-4">
            <div className="min-w-0 text-sm leading-tight">
              <p className="truncate font-semibold" title={userName}>
                {userName}
              </p>
              <p className="text-muted truncate" title={companyName}>
                {companyName}
              </p>
            </div>
            <Button onClick={onSignOut}>
              <Icon name="logout" />
              Đăng xuất
            </Button>
          </div>
        </div>
      </header>
      <main id="content" tabIndex={-1} className="w-full min-w-0 px-4 pb-8 sm:px-6 lg:pt-4">
        <div className="grid grid-cols-[minmax(0,1fr)] gap-4">{children}</div>
      </main>
    </div>
  );
}
