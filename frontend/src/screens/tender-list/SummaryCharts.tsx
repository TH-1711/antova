import type { TenderSummaryData } from './summarize';

/* Hai hình nhỏ chỉ để nhìn tỷ lệ. Con số luôn viết bằng chữ bên cạnh. */

const CATEGORY_COLORS: Record<string, { fill: string; bg: string }> = {
  'Phần mềm': { fill: 'fill-series-1', bg: 'bg-series-1' },
  'Thiết bị': { fill: 'fill-series-2', bg: 'bg-series-2' },
  'Dịch vụ': { fill: 'fill-series-3', bg: 'bg-series-3' },
  'Xây lắp': { fill: 'fill-series-4', bg: 'bg-series-4' },
};
const OTHER_COLOR = { fill: 'fill-control', bg: 'bg-control' };
const PRICE_COLORS = { high: 'bg-series-1', mid: 'bg-series-2', low: 'bg-series-3' };
const DOTS = 60;

export function CategorySplit({ categories, total }: Pick<TenderSummaryData, 'categories' | 'total'>) {
  return (
    <>
      <svg viewBox="0 0 100 8" preserveAspectRatio="none" className="my-2 h-2 w-full" aria-hidden="true">
        {categories.map((c, i) => (
          <rect
            key={c.name}
            x={(categories.slice(0, i).reduce((sum, p) => sum + p.count, 0) / total) * 100}
            width={Math.max((c.count / total) * 100 - 1, 0.5)}
            height="8"
            className={(CATEGORY_COLORS[c.name] ?? OTHER_COLOR).fill}
          />
        ))}
      </svg>
      <ul className="flex flex-wrap gap-x-3 gap-y-1 text-sm">
        {categories.map((c) => (
          <li key={c.name} className="flex items-center gap-1.5">
            <span className={`size-2 rounded-full ${(CATEGORY_COLORS[c.name] ?? OTHER_COLOR).bg}`} />
            {c.name} {c.count}
          </li>
        ))}
      </ul>
    </>
  );
}

type PriceProps = Pick<TenderSummaryData, 'priceGroups' | 'totalPrice'> & {
  format: (value: number) => string;
};

export function PriceDots({ priceGroups, totalPrice, format }: PriceProps) {
  return (
    <ul className="mt-2 flex gap-3">
      {priceGroups.map((group) => (
        <li key={group.key} className="min-w-0 flex-1 text-sm">
          <p className="text-muted">{group.label}</p>
          <p className="font-semibold">{format(group.sum)}</p>
          <div className="mt-1.5 flex flex-wrap gap-0.5" aria-hidden="true">
            {Array.from({ length: Math.max(1, Math.round((group.sum / totalPrice) * DOTS)) }, (_, i) => (
              <span key={i} className={`size-2 rounded-xs ${PRICE_COLORS[group.key]}`} />
            ))}
          </div>
        </li>
      ))}
    </ul>
  );
}
