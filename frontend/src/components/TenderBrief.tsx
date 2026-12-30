import { formatMoney } from '@/lib/format';

type Props = { name: string; investor: string; price: number };

/** Đang làm hồ sơ cho gói nào: tên gói, chủ đầu tư và giá gói thầu. */
export function TenderBrief({ name, investor, price }: Props) {
  return (
    <div className="mt-2 min-w-0 wrap-break-word">
      <p className="text-base font-semibold">{name}</p>
      <p className="text-muted">
        Chủ đầu tư: {investor} · Giá gói thầu: {formatMoney(price)}
      </p>
    </div>
  );
}
