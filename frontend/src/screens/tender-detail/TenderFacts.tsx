import { HeroCard } from '@/components/HeroCard';
import { Icon, type IconName } from '@/components/Icon';
import type { Tender } from '@/lib/api';
import { daysLeft, formatDateTime, formatMoney, formatShortMoney } from '@/lib/format';

/** Giá gói là số chính, bốn thông tin còn lại mỗi cái một ô có hình. */
export function TenderFacts({ tender }: { tender: Tender }) {
  const facts: { icon: IconName; term: string; value: string }[] = [
    { icon: 'building', term: 'Chủ đầu tư', value: tender.investor },
    { icon: 'folder', term: 'Lĩnh vực', value: tender.category },
    { icon: 'radar', term: 'Địa bàn', value: tender.province },
    { icon: 'calendar', term: 'Đóng thầu', value: `${formatDateTime(tender.closingAt)} (${daysLeft(tender.closingAt)})` },
  ];
  const [amount = '', unit] = formatShortMoney(tender.estimatedPrice).split(' ');
  return (
    <div className="rounded-panel border-line grid overflow-hidden border *:first:rounded-none lg:grid-cols-[1fr_1.6fr]">
      <HeroCard label="Giá gói" value={amount} unit={unit && `${unit} đồng`} note={formatMoney(tender.estimatedPrice)} />
      <section aria-label="Thông tin chung" className="bg-surface p-5 sm:p-6">
        <dl className="grid gap-3 sm:grid-cols-2">
          {facts.map((fact) => (
            <div key={fact.term} className="bg-canvas rounded-control flex min-w-0 items-center gap-3 p-3">
              <span className="bg-wash text-primary grid size-10 shrink-0 place-items-center rounded-full">
                <Icon name={fact.icon} />
              </span>
              <div className="min-w-0">
                <dt className="text-muted text-sm">{fact.term}</dt>
                <dd className="font-semibold wrap-break-word">{fact.value}</dd>
              </div>
            </div>
          ))}
        </dl>
      </section>
    </div>
  );
}
