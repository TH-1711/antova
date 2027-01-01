import { Navigate, Outlet } from 'react-router';
import { AppShell } from '@/components/AppShell';
import { signOut, useSession } from '@/lib/session';

const NAV = [
  { group: 'Đấu thầu', to: '/tenders', label: 'Thông tin thầu', icon: 'file' },
  { group: 'Đấu thầu', to: '/bao-som', label: 'Báo sớm', icon: 'calendar' },
  { group: 'Đấu thầu', to: '/taste-profile', label: 'Khẩu vị gói thầu', icon: 'list' },
  { group: 'Đấu thầu', to: '/bids', label: 'Quản lý dự thầu', icon: 'clipboard' },
  { group: 'Đấu thầu', to: '/risk-radar', label: 'Radar Rủi Ro', icon: 'radar' },
  { group: 'AI Workspace', to: '/ai-hub', label: 'AI Hub', icon: 'network' },
  { group: 'AI Workspace', to: '/tovabot', label: 'TovaBot', icon: 'bot' },
  { group: 'Doanh nghiệp', to: '/company', label: 'Năng lực công ty', icon: 'building', adminOnly: true },
] as const;

export function GuestOnly() {
  return useSession() ? <Navigate to="/tenders" replace /> : <Outlet />;
}

/** Chỉ để giao diện không mời vào chỗ máy chủ sẽ trả 403. Quyền thật kiểm ở backend. */
export function AdminOnly() {
  return useSession()?.user.role === 'ADMIN' ? <Outlet /> : <Navigate to="/tenders" replace />;
}

export function SignedInLayout() {
  const session = useSession();
  if (!session) return <Navigate to="/login" replace />;
  const nav = NAV.filter((item) => !('adminOnly' in item) || session.user.role === 'ADMIN');
  return (
    <AppShell
      nav={nav}
      userName={session.user.fullName}
      companyName={session.user.companyName}
      onSignOut={signOut}
    >
      <Outlet />
    </AppShell>
  );
}
