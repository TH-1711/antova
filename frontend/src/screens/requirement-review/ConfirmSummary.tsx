import { useEffect, useRef } from 'react';
import { Link, useLocation } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { GuardTag } from '@/components/GuardTag';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { isClosed } from '@/lib/format';
import { DraftAction } from './DraftAction';

type Props = {
  tenderId: string;
  closingAt?: string;
  requirements: Requirement[];
  redoing: boolean;
  aiMode: 'MOCK' | 'API' | null;
};

/** Tổng kết khi đã xác nhận đủ. Bấm một dòng để quay lại xem trang gốc của yêu cầu đó. */
export function ConfirmSummary({ tenderId, closingAt, requirements, redoing, aiMode }: Props) {
  const { state } = useLocation();
  const title = useRef<HTMLHeadingElement>(null);
  useEffect(() => {
    if (state === 'finished') title.current?.focus();
  }, [state]);

  return (
    <section className="rounded-panel border-line bg-surface grid grid-cols-1 gap-3 border p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 ref={title} tabIndex={-1} className="text-success flex items-center gap-2">
          <Icon name="check" />
          Đã xác nhận đủ {requirements.length}/{requirements.length} yêu cầu
        </h2>
        <div className="flex flex-wrap items-center gap-3">
          <LinkButton to={`/tenders/${tenderId}/dossier`}>Xem bảng hồ sơ</LinkButton>
          <DraftAction tenderId={tenderId} />
        </div>
      </div>
      {closingAt && isClosed(closingAt) && (
        <p className="text-warning font-semibold">Gói này đã đóng thầu. Kiểm tra lại hạn trước khi soạn hồ sơ.</p>
      )}
      <AiModeTag mode={aiMode} />
      <p role="status" className="text-warning font-semibold empty:hidden">
        {redoing && 'Đang trích lại, xác nhận trên bản này sẽ mất khi bản mới xong.'}
      </p>
      <ul className="divide-line border-line grid grid-cols-1 divide-y border-t">
        {requirements.map((r) => (
          <li key={r.id}>
            <Link to={{ search: `?r=${r.id}` }} className="hover:bg-wash flex min-h-11 items-center justify-between gap-3 px-1 py-2">
              <span className="min-w-0 wrap-break-word">
                {r.name} · {r.condition} {r.edited && <Tag tone="info">Đã sửa</Tag>}{' '}
                {!r.guardPassed && <GuardTag />}
              </span>
              <span className="text-muted shrink-0 tabular-nums">tr. {r.page}</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  );
}
