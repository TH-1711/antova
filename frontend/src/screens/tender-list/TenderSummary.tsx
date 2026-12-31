import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { daysUntil, formatClosing, formatMoney, formatShortMoney } from '@/lib/format';
import { CategorySplit, PriceDots } from './SummaryCharts';
import type { TenderSummaryData } from './summarize';

const BIG = 'text-4xl font-bold tracking-tight tabular-nums';
const TOO_MANY = <p className="text-muted">Quá nhiều gói để cộng. Lọc hẹp hơn để xem.</p>;

function CountCard({ data }: { data: TenderSummaryData }) {
  return (
    <Panel title="Số gói">
      <p>
        <span className={BIG}>{data.total}</span> gói
      </p>
      {data.complete && data.total > 0 && <CategorySplit categories={data.categories} total={data.total} />}
    </Panel>
  );
}

function PriceCard({ data: { complete, totalPrice, priceGroups } }: { data: TenderSummaryData }) {
  return (
    <Panel title="Tổng giá gói">
      {complete ? (
        <>
          <p className={BIG}>{formatShortMoney(totalPrice)}</p>
          {totalPrice > 0 && <p className="text-muted text-sm">{formatMoney(totalPrice)}</p>}
          <PriceDots priceGroups={priceGroups} totalPrice={totalPrice} format={formatShortMoney} />
        </>
      ) : (
        TOO_MANY
      )}
    </Panel>
  );
}

function noDeadline({ total, complete }: TenderSummaryData) {
  if (total === 0) return 'Không có gói nào.';
  return complete ? 'Mọi gói đã đóng thầu.' : 'Lọc hẹp hơn để xem hạn gần nhất.';
}

function DeadlineCard({ data }: { data: TenderSummaryData }) {
  const { next } = data;
  return (
    <Panel title="Hạn gần nhất">
      {next ? (
        <>
          <p>
            <span className={BIG}>{daysUntil(next.closingAt)}</span> ngày
          </p>
          <Link to={`/tenders/${next.id}`} className="hover:text-primary block py-1 font-semibold wrap-break-word hover:underline">
            {next.name}
          </Link>
          <p className="text-muted text-sm">Đóng {formatClosing(next.closingAt)}</p>
        </>
      ) : (
        <p className="text-muted">{noDeadline(data)}</p>
      )}
    </Panel>
  );
}

type Props = { data?: TenderSummaryData; error?: string; loading: boolean; onRetry: () => void };

/** Ba thẻ số liệu của mọi gói khớp bộ lọc, không chỉ trang đang xem. */
export function TenderSummary({ data, error, loading, onRetry }: Props) {
  if (error) return <Alert action={<Button onClick={onRetry}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <Panel>
        <p role="status" className="text-muted py-8 text-center">
          Đang tính số liệu…
        </p>
      </Panel>
    );
  }
  return (
    <div aria-busy={loading} className="grid gap-4 aria-busy:opacity-60 md:grid-cols-3">
      <CountCard data={data} />
      <PriceCard data={data} />
      <DeadlineCard data={data} />
    </div>
  );
}
