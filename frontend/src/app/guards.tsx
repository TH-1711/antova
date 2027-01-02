import { Navigate, Outlet, useLocation } from 'react-router';
import { TovaDock } from '@/screens/tovabot/TovaDock';
import { AppShell } from '@/components/AppShell';
import { ROLE_LABELS } from '@/lib/departments';
import { signOut, useSession } from '@/lib/session';
import { useShellData } from './useShellData';

const NAV = [
  { group: 'Đấu thầu', to: '/tenders', icon: 'file', label: 'Thông tin thầu' },
  {
    group: 'Đấu thầu',
    to: '/bids',
    icon: 'clipboard',
    label: 'Quản lý dự thầu',
  },
  {
    group: 'Đấu thầu',
    to: '/risk-radar',
    icon: 'radar',
    label: 'Radar Rủi Ro',
  },
  { group: 'AI Workspace', to: '/ai-hub', icon: 'network', label: 'AI Hub' },
  {
    group: 'Doanh nghiệp',
    to: '/company',
    icon: 'building',
    label: 'Năng lực công ty',
    adminOnly: true,
  },
  {
    group: 'Doanh nghiệp',
    to: '/departments',
    icon: 'users',
    label: 'Phòng ban',
    adminOnly: true,
  },
] as const;

export function GuestOnly() {
  const from = (useLocation().state as { from?: string } | null)?.from;
  return useSession() ? <Navigate to={from ?? '/tenders'} replace /> : <Outlet />;
}

/** Chỉ để giao diện không mời vào chỗ máy chủ sẽ trả 403. Quyền thật kiểm ở backend. */
export function AdminOnly() {
  return useSession()?.user.role === 'ADMIN' ? <Outlet /> : <Navigate to="/tenders" replace />;
}

function Shell({ session }: { session: NonNullable<ReturnType<typeof useSession>> }) {
  const { counts, alerts } = useShellData();
  const { pathname } = useLocation();
  const admin = session.user.role === 'ADMIN';
  const nav = NAV.filter((item) => !('adminOnly' in item) || admin).map((item) => ({
    ...item,
    count: counts[item.to],
  }));
  return (
    <AppShell
      nav={nav}
      userName={session.user.fullName}
      userDetail={`${ROLE_LABELS[session.user.role]} · ${session.user.companyName}`}
      alerts={alerts}
      dock={<TovaDock badge={alerts.length} place={nav.find((i) => pathname.startsWith(i.to))?.label ?? 'ANTOVA'} />}
      onSignOut={signOut}
    >
      <Outlet />
    </AppShell>
  );
}

export function SignedInLayout() {
  const session = useSession();
  const { pathname, search } = useLocation();
  if (!session) return <Navigate to="/login" replace state={{ from: pathname + search }} />;
  return <Shell session={session} />;
}
