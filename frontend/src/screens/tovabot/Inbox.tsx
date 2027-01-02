import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { loadInbox } from '@/lib/inbox';
import { useQuery } from '@/lib/useQuery';

/** Tab Hộp việc: mọi việc đang chờ bạn, tính từ trạng thái thật của các gói. */
export function Inbox() {
  const { data, error } = useQuery('inbox', loadInbox);
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải hộp việc…</p>;
  return (
    <Panel title="Hộp việc">
      {data.items.length === 0 && <EmptyState title="Chưa có việc nào cần bạn xử lý" />}
      <ul className="divide-line grid divide-y">
        {data.items.map((item) => (
          <li key={item.id} className="py-2">
            <Link to={item.to} className="hover:text-primary grid">
              <span className="font-semibold wrap-break-word">{item.title}</span>
              <span className="text-muted">{item.detail}</span>
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
