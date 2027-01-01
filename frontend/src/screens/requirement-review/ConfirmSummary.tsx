import { useEffect, useRef } from 'react';
import { useLocation } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { RouteSteps, type RouteStep } from '@/components/RouteSteps';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { isClosed } from '@/lib/format';
import { DraftAction } from './DraftAction';
import { RequirementSheet } from './RequirementSheet';

type Props = {
  tenderId: string;
  closingAt?: string;
  requirements: Requirement[];
  redoing: boolean;
  aiMode: 'MOCK' | 'API' | null;
};

const routeFor = (count: number): RouteStep[] => [
  { title: 'Hồ sơ mời thầu', note: 'Đã có nội dung', icon: 'upload', state: 'done' },
  { title: 'AI trích yêu cầu', note: `${count} yêu cầu kèm số trang`, icon: 'bot', state: 'done' },
  { title: 'Bạn xác nhận', note: `${count}/${count} phiếu`, icon: 'check', state: 'done' },
  { title: 'Soạn hồ sơ dự thầu', note: 'Đối chiếu rồi soạn', icon: 'pen', state: 'current' },
];

/** Đếm phiếu theo mức hậu quả, giữ thứ tự xuất hiện. */
function SeverityCounts({ requirements }: { requirements: Requirement[] }) {
  const counts = new Map<string, number>();
  for (const r of requirements) counts.set(r.severity, (counts.get(r.severity) ?? 0) + 1);
  return (
    <ul className="flex flex-wrap gap-2">
      {[...counts].map(([severity, count]) => (
        <li key={severity}>
          <Tag tone={/gây loại/i.test(severity) ? 'danger' : 'neutral'}>
            {severity}: {count}
          </Tag>
        </li>
      ))}
    </ul>
  );
}

/** Tổng kết khi đã xác nhận đủ, trình bày như một bộ hồ sơ. Bấm một phiếu để quay lại xem trang gốc. */
export function ConfirmSummary({ tenderId, closingAt, requirements, redoing, aiMode }: Props) {
  const { state } = useLocation();
  const title = useRef<HTMLHeadingElement>(null);
  useEffect(() => {
    if (state === 'finished') title.current?.focus();
  }, [state]);

  return (
    <>
      <RouteSteps label="Lộ trình làm hồ sơ" steps={routeFor(requirements.length)} />
      <section aria-label="Bộ hồ sơ yêu cầu" className="min-w-0">
        {/* Gáy bìa hồ sơ */}
        <p className="rounded-t-panel bg-navy text-surface flex w-fit items-center gap-2 px-6 py-3 font-semibold">
          <Icon name="folder" />
          Bộ hồ sơ yêu cầu
        </p>
        <div className="rounded-panel border-navy bg-wash grid grid-cols-1 gap-4 rounded-tl-none border-2 p-4 sm:p-6">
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
          <div className="flex flex-wrap items-center gap-2">
            <SeverityCounts requirements={requirements} />
            <AiModeTag mode={aiMode} />
          </div>
          <p role="status" className="text-warning font-semibold empty:hidden">
            {redoing && 'Đang trích lại, xác nhận trên bản này sẽ mất khi bản mới xong.'}
          </p>
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            {requirements.map((r) => (
              <RequirementSheet key={r.id} requirement={r} />
            ))}
          </ul>
        </div>
      </section>
    </>
  );
}
