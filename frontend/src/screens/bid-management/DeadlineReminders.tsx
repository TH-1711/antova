import { Link } from 'react-router';
import { Panel } from '@/components/Panel';
import { bidApi } from '@/lib/bids';
import { daysLeft, formatDateTime } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';

/** Lời nhắc do lịch chạy mỗi ngày tạo. Không có gì để nhắc, hoặc tải lỗi, thì không hiện khối này. */
export function DeadlineReminders() {
  const { data } = useQuery('deadline-reminders', (signal) => bidApi.reminders(signal));
  if (!data?.length) return null;
  return (
    <Panel title="Sắp đóng thầu">
      <ul className="grid gap-2">
        {data.map((r) => (
          <li key={r.bidId} className="flex flex-wrap items-baseline justify-between gap-2">
            <Link to={`/tenders/${r.tenderId}/dossier`} className="text-primary font-semibold underline">
              {r.tenderName}
            </Link>
            <span className="text-warning">
              {formatDateTime(r.closingAt)} ({daysLeft(r.closingAt)})
            </span>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
