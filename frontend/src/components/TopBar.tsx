import { useEffect } from 'react';
import { Link, useLocation } from 'react-router';
import { AlertDrawer, type ShellAlert } from './AlertDrawer';
import { Icon } from './Icon';
import type { NavItem } from './SideNav';

/** Tên trang con trong đường dẫn. Khớp từ trên xuống, dòng cụ thể đứng trước. */
const PAGES: readonly [RegExp, string, string?][] = [
  [/^\/tenders\/[^/]+\/requirements$/, 'HSMT'],
  [/^\/tenders\/[^/]+\/recommendation$/, 'AI Recommendation'],
  [/^\/tenders\/[^/]+\/dossier\/upload$/, 'Tải hồ sơ lên'],
  [/^\/tenders\/[^/]+\/dossier$/, 'Kiểm tra hồ sơ'],
  [/^\/tenders\/[^/]+\/assessment$/, 'Đánh giá năng lực'],
  [/^\/tenders\/[^/]+$/, 'Chi tiết gói'],
  [/^\/bids\/[^/]+(\/[a-z]+)?$/, 'Gói dự thầu'],
  [/^\/ai-hub\/new$/, 'Tạo Hub'],
  [/^\/ai-hub\/agents$/, 'Thư viện agent'],
  [/^\/ai-hub\/ask$/, 'Hỏi phòng ban'],
  [/^\/ai-hub\/[^/]+$/, 'Hub của gói'],
];

const OUTSIDE_NAV: Record<string, string> = { '/tovabot': 'TovaBot', '/profile': 'Hồ sơ của bạn' };

function Breadcrumb({ nav }: { nav: readonly NavItem[] }) {
  const { pathname } = useLocation();
  const page = PAGES.find(([match]) => match.test(pathname));
  const parent = nav.find((item) => (page?.[2] ?? pathname).startsWith(item.to));
  const title = parent?.label ?? OUTSIDE_NAV[pathname] ?? 'ANTOVA';
  const tabTitle = [page?.[1], title].filter(Boolean).join(' · ');
  useEffect(() => {
    document.title = tabTitle === 'ANTOVA' ? 'ANTOVA' : `${tabTitle} · ANTOVA`;
  }, [tabTitle]);
  return (
    <nav aria-label="Đường dẫn" className="flex min-w-0 flex-wrap items-center gap-2 text-xs">
      {parent && page ? (
        <>
          <Link to={parent.to} className="text-primary hover:underline">
            {title}
          </Link>
          <Icon name="next" />
          <span aria-current="page" className="truncate font-semibold">
            {page[1]}
          </span>
        </>
      ) : (
        <span aria-current="page" className="truncate font-semibold">
          {title}
        </span>
      )}
    </nav>
  );
}

export function TopBar({ nav, alerts }: { nav: readonly NavItem[]; alerts: readonly ShellAlert[] }) {
  return (
    <div className="border-line bg-surface sticky top-0 z-20 flex min-h-15 flex-wrap items-center justify-between gap-2 border-b px-3 lg:px-7">
      <Breadcrumb nav={nav} />
      <AlertDrawer alerts={alerts} />
    </div>
  );
}
