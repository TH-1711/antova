import { PageHeader } from '@/components/PageHeader';
import type { Requirement, Tender } from '@/lib/api';
import { closingIn } from '@/lib/format';

type Props = { tender?: Tender; requirements: Requirement[] };

/** Đầu trang: mã gói, tiến độ xác nhận theo từng ô và hạn đóng thầu. */
export function ReviewHeader({ tender, requirements }: Props) {
  const confirmed = requirements.filter((r) => r.confirmed).length;

  return (
    <div className="border-ink border-b-3 pb-3">
      <PageHeader
        code={tender?.code}
        title="Xác nhận yêu cầu"
        action={
          <div className="grid gap-1 sm:justify-items-end">
            {requirements.length > 0 && (
              <>
                <p role="status" className="font-semibold tabular-nums">
                  Đã xác nhận {confirmed}/{requirements.length}
                </p>
                <div aria-hidden="true" className="flex max-w-xs flex-wrap gap-1 sm:justify-end">
                  {requirements.map((r) => (
                    <span key={r.id} className={`h-2 w-10 rounded-full ${r.confirmed ? 'bg-success' : 'bg-line'}`} />
                  ))}
                </div>
              </>
            )}
            {tender && <p className="text-warning font-semibold">{closingIn(tender.closingAt)}</p>}
          </div>
        }
      />
    </div>
  );
}
