import { useState } from 'react';
import { Link, useLocation } from 'react-router';
import tova from '@/assets/tova.webp';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { useSession } from '@/lib/session';
import { DockChat } from './DockChat';

type Props = { badge: number; place: string };

function Head({ onClose }: { onClose: () => void }) {
  const name = useSession()?.user.fullName.trim().split(/\s+/).at(-1);
  return (
    <div className="bg-banner flex items-center gap-3 p-4">
      <img src={tova} alt="" className="size-11 object-contain" />
      <div className="min-w-0 flex-1">
        <h2 className="text-navy text-base">TovaBot</h2>
        <p className="text-muted truncate text-xs">AI Agent cá nhân của {name}</p>
      </div>
      <Link to="/tovabot" aria-label="Mở trang TovaBot" className="text-primary grid size-10 place-items-center">
        <Icon name="open" />
      </Link>
      <Button aria-label="Thu nhỏ TovaBot" onClick={onClose}>
        <Icon name="x" />
      </Button>
    </div>
  );
}

/** Nút TovaBot nổi và khung chat mở ngay trên trang đang xem. */
export function TovaDock({ badge, place }: Props) {
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();
  if (pathname === '/tovabot') return null;
  if (!open) {
    return (
      <button
        type="button"
        onClick={() => setOpen(true)}
        aria-label="Hỏi TovaBot"
        className="fixed right-4 bottom-4 z-30 grid justify-items-center"
      >
        <span className="relative">
          <img src={tova} alt="" className="size-16 object-contain" />
          {badge > 0 && (
            <span className="bg-warning text-surface absolute top-0 -right-1 grid size-6 place-items-center rounded-full text-xs font-bold">
              {badge}
            </span>
          )}
        </span>
        <span className="bg-navy text-surface shadow-panel rounded-full px-3 py-0.5 text-xs font-bold">TovaBot</span>
      </button>
    );
  }
  return (
    <section
      aria-label="TovaBot"
      onKeyDown={(e) => e.key === 'Escape' && !e.defaultPrevented && setOpen(false)}
      className="border-line bg-surface shadow-panel fixed right-3 bottom-3 z-30 flex h-[min(40rem,calc(100dvh-1.5rem))] w-[min(26rem,calc(100vw-1.5rem))] flex-col overflow-hidden rounded-panel border"
    >
      <Head onClose={() => setOpen(false)} />
      <p className="border-line text-muted flex items-center gap-2 border-b px-4 py-2 text-xs">
        <Icon name="building" />
        {place}
      </p>
      <DockChat path={pathname} />
    </section>
  );
}
