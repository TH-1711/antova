import { useState, type ReactNode } from 'react';
import { useLocation } from 'react-router';
import logo from '@/assets/antova-on-light.svg';
import type { ShellAlert } from './AlertDrawer';
import { useStoredFlag } from '@/lib/useStoredFlag';
import { Button } from './Button';
import { Icon } from './Icon';
import { Account, SideNav, TovaCard, type NavItem } from './SideNav';
import { TruncateTooltip } from './TruncateTooltip';
import { TopBar } from './TopBar';

type Props = {
  nav: readonly NavItem[];
  userName: string;
  userDetail: string;
  alerts: readonly ShellAlert[];
  /** Khung chat nổi, đặt ngoài vùng nội dung. */
  dock?: ReactNode;
  onSignOut: () => void;
  children: ReactNode;
};

function Brand({ collapsed, onToggle, children }: { collapsed: boolean; onToggle: () => void; children: ReactNode }) {
  const label = collapsed ? 'Mở rộng menu' : 'Thu nhỏ menu';
  return (
    <div
      className={`flex items-center justify-between gap-2 px-1.5 lg:pb-4 ${collapsed ? 'lg:justify-center lg:px-0' : ''}`}
    >
      <img src={logo} alt="ANTOVA" className={`h-10 ${collapsed ? 'lg:hidden' : ''}`} />
      <button
        type="button"
        onClick={onToggle}
        aria-label={label}
        data-tip={label}
        className="text-muted hover:bg-canvas hover:text-primary rounded-control hidden size-10 place-items-center lg:grid"
      >
        <span className={collapsed ? 'rotate-180' : ''}>
          <Icon name="panel" />
        </span>
      </button>
      {children}
    </div>
  );
}

export function AppShell({ nav, userName, userDetail, alerts, dock, onSignOut, children }: Props) {
  const [open, setOpen] = useState(false);
  const [collapsed, toggle] = useStoredFlag('antova.navCollapsed');
  const pick = () => setOpen(false);
  const tova = useLocation().pathname === '/tovabot';
  const columns = collapsed ? 'lg:grid-cols-[4.5rem_minmax(0,1fr)]' : 'lg:grid-cols-[14rem_minmax(0,1fr)]';

  return (
    <div className={`grid min-h-dvh grid-cols-[minmax(0,1fr)] content-start ${columns}`}>
      <a
        href="#content"
        className="bg-surface text-primary sr-only z-30 rounded-full px-4 py-3 font-semibold focus:not-sr-only focus:absolute"
      >
        Đến nội dung chính
      </a>
      <div className="border-line bg-surface flex min-w-0 flex-col border-b px-3 py-3 lg:sticky lg:top-0 lg:h-dvh lg:overflow-x-hidden lg:overflow-y-auto lg:border-r lg:border-b-0 lg:py-5">
        <Brand collapsed={collapsed} onToggle={toggle}>
          <Button className="lg:hidden" aria-expanded={open} aria-controls="menu" onClick={() => setOpen(!open)}>
            <Icon name="menu" />
            Menu
          </Button>
        </Brand>
        <div id="menu" className={`${open ? 'flex' : 'hidden'} grow flex-col pt-3 lg:flex lg:pt-0`}>
          <TovaCard count={alerts.length} collapsed={collapsed} onPick={pick} />
          <SideNav nav={nav} collapsed={collapsed} onPick={pick} />
          <Account userName={userName} detail={userDetail} collapsed={collapsed} onSignOut={onSignOut} onPick={pick} />
        </div>
      </div>
      <div className={`min-w-0 ${tova ? 'bg-tova' : ''}`}>
        <TopBar nav={nav} alerts={alerts} />
        <main
          id="content"
          tabIndex={-1}
          className="mx-auto grid w-full max-w-[96rem] grid-cols-[minmax(0,1fr)] gap-4 px-3 pt-6 pb-28 lg:px-7"
        >
          {children}
        </main>
      </div>
      {dock}
      <TruncateTooltip />
    </div>
  );
}
