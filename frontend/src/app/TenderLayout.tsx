import { Outlet, useLocation, useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { DeadlineTag } from '@/components/DeadlineTag';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { api } from '@/lib/api';
import { formatMoney, isClosed } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { DecisionBar } from '@/screens/assessment/DecisionBar';

const TABS = [
  { path: '/assessment', label: 'Đánh giá năng lực', icon: 'check' as const },
  { path: '/recommendation', label: 'AI Recommendation', icon: 'award' as const },
  { path: '/requirements', label: 'HSMT', icon: 'book' as const },
  { path: '', label: 'Thông tin gói', icon: 'file' as const },
];

/** Phần chung của một gói thầu: tiêu đề, quyết định tham gia và 4 tab. Nội dung tab là route con. */
export function TenderLayout() {
  const { tenderId = '' } = useParams();
  const { pathname } = useLocation();
  const { data, error, reload } = useQuery(`layout|${tenderId}`, (signal) => api.tender(tenderId, signal));
  const base = `/tenders/${tenderId}`;
  return (
    <>
      <BackLink to="/tenders">Thông tin thầu</BackLink>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang tải gói thầu…</p>}
      {data && (
        <>
          <PageHeader
            title={data.name}
            code={`${data.code} · ${data.investor} · ${formatMoney(data.estimatedPrice)}`}
            action={<DeadlineTag closingAt={data.closingAt} />}
          />
          <DecisionBar key={tenderId} tenderId={tenderId} closed={isClosed(data.closingAt)} />
        </>
      )}
      <TabLinks
        label="Phần của gói thầu"
        tabs={TABS.map((t) => ({
          to: base + t.path,
          icon: t.icon,
          label: t.label,
          active: pathname === base + t.path,
        }))}
      />
      <Outlet />
    </>
  );
}
