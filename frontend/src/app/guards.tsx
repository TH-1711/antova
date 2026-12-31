import { Navigate, Outlet } from 'react-router';
import { AppShell } from '@/components/AppShell';
import { api } from '@/lib/api';
import { signOut, signOutHereOnly, useSession } from '@/lib/session';
import { useAction } from '@/lib/useAction';

const NAV = [
  { to: '/tovabot', label: 'TovaBot', icon: 'bot' },
  { to: '/tenders', label: 'Thông tin thầu', icon: 'file' },
  { to: '/bids', label: 'Quản lý dự thầu', icon: 'clipboard' },
  { to: '/company', label: 'Năng lực công ty', icon: 'building' },
  { to: '/risk-radar', label: 'Radar Rủi Ro', icon: 'radar' },
  { to: '/ai-hub', label: 'AI Hub', icon: 'network' },
] as const;

export function GuestOnly() {
  return useSession() ? <Navigate to="/tenders" replace /> : <Outlet />;
}

export function SignedInLayout() {
  const session = useSession();
  const { pending, run } = useAction();
  if (!session) return <Navigate to="/login" replace />;

  const { token } = session;
  async function logout() {
    if (await run(api.logout)) signOut();
    else signOutHereOnly(token);
  }

  return (
    <AppShell
      nav={NAV}
      userName={session.user.fullName}
      companyName={session.user.companyName}
      signingOut={pending}
      onSignOut={logout}
    >
      <Outlet />
    </AppShell>
  );
}
