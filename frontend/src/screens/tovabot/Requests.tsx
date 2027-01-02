import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import { hubLink } from '@/lib/hubs';
import { infoRequestApi } from '@/lib/infoRequests';
import { companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';

const STATUS = {
  OPEN: { label: 'Chờ trả lời', tone: 'warning' },
  ANSWERED: { label: 'Đã trả lời', tone: 'success' },
  CANCELLED: { label: 'Đã hủy', tone: 'neutral' },
} as const;

async function load(signal: AbortSignal) {
  const [page, bids] = await Promise.all([infoRequestApi.list(signal), companyBids(signal)]);
  return { requests: page.data, names: new Map(bids.map((b) => [b.id, b.tender.name])) };
}

/** Tab Yêu cầu & phản hồi: thông tin agent đang xin thêm và đã được trả lời. */
export function Requests() {
  const { data, error } = useQuery('info-requests', load);
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải yêu cầu…</p>;
  return (
    <Panel title="Yêu cầu & phản hồi">
      {data.requests.length === 0 && <EmptyState title="Chưa có yêu cầu bổ sung nào" />}
      <ul className="divide-line grid divide-y">
        {data.requests.map((r) => (
          <li key={r.id} className="grid gap-1 py-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <Link to={hubLink(r.bidId)} className="hover:text-primary font-semibold wrap-break-word">
                {data.names.get(r.bidId) ?? 'Gói đã bỏ theo dõi'}
              </Link>
              <Tag tone={STATUS[r.status].tone}>{STATUS[r.status].label}</Tag>
            </div>
            <p className="text-muted">
              {r.agent} hỏi lúc {formatDateTime(r.createdAt)}
            </p>
            <ul className="grid gap-1">
              {r.questions.map((q) => (
                <li key={q.question} className="wrap-break-word">
                  {q.question}
                </li>
              ))}
            </ul>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
