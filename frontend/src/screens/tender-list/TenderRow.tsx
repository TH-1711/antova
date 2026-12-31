import { Link } from 'react-router';
import { Monogram } from '@/components/Monogram';
import { Tag } from '@/components/Tag';
import type { Tender } from '@/lib/api';
import { daysLeft, formatClosing, formatMoney, isClosed } from '@/lib/format';

/** Một gói trong danh sách. Màn rộng thì thẳng cột, màn hẹp thì xếp dọc bên phải chữ cái lĩnh vực. */
export function TenderRow({ tender }: { tender: Tender }) {
  return (
    <li className="border-line grid grid-cols-[2.5rem_minmax(0,1fr)] items-center gap-x-3 gap-y-1 border-t py-3 xl:grid-cols-[2.5rem_minmax(0,1fr)_10.5rem_11rem_7.5rem]">
      <div className="self-start xl:self-center">
        <Monogram text={tender.category} />
      </div>
      <div className="min-w-0 wrap-break-word">
        <Link to={`/tenders/${tender.id}`} className="hover:text-primary font-semibold hover:underline">
          {tender.name}
        </Link>
        <p className="text-muted text-sm">{tender.investor}</p>
        <p className="text-muted text-sm">
          {tender.code} · {tender.category}
        </p>
      </div>
      <p className="col-start-2 tabular-nums xl:col-start-auto">
        <span className="text-muted xl:sr-only">Đóng thầu </span>
        {formatClosing(tender.closingAt)}
      </p>
      <p className="col-start-2 font-semibold tabular-nums xl:col-start-auto xl:text-right">
        <span className="text-muted font-normal xl:sr-only">Giá gói </span>
        {formatMoney(tender.estimatedPrice)}
      </p>
      <div className="col-start-2 justify-self-start xl:col-start-auto xl:justify-self-end">
        <Tag tone={isClosed(tender.closingAt) ? 'neutral' : 'open'}>{daysLeft(tender.closingAt)}</Tag>
      </div>
    </li>
  );
}
