import { Navigate, Outlet, useLocation, useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { AlertBanner } from '@/components/AlertBanner';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { NextStepBar } from '@/components/NextStepBar';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { Tag } from '@/components/Tag';
import { aiHubApi } from '@/lib/aiHub';
import { stageOf } from '@/lib/bidStage';
import type { Bid } from '@/lib/bids';
import { formatMoney } from '@/lib/format';
import { hubApi } from '@/lib/hubs';
import { loadInbox } from '@/lib/inbox';
import { nextStepOf } from '@/lib/nextStep';
import { companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { useRuns } from '@/lib/useRuns';

const TABS = [
  { path: '', label: 'Tổng quan', icon: 'list' as const },
  { path: '/plan', label: 'Kế hoạch', icon: 'calendar' as const },
  { path: '/docs', label: 'Tài liệu', icon: 'folder' as const },
  { path: '/matrix', label: 'Ma trận đáp ứng', icon: 'check' as const },
  { path: '/risk', label: 'Rủi ro', icon: 'radar' as const },
  { path: '/approve', label: 'Duyệt nội bộ', icon: 'shield' as const },
  { path: '/result', label: 'Nộp & kết quả', icon: 'send' as const },
  { path: '/history', label: 'Lịch sử', icon: 'clock' as const },
];

function BidAlert({ bidId }: { bidId: string }) {
  const { data } = useQuery(`inbox:${bidId}`, loadInbox);
  const item = data?.items.find((i) => i.bidId === bidId);
  if (!item) return null;
  return (
    <AlertBanner
      title={item.detail}
      detail="Việc đang chờ bạn ở gói này."
      action={<LinkButton to={item.to}>Xem và xử lý</LinkButton>}
    />
  );
}

function Frame({ bid, reload }: { bid: Bid; reload: () => void }) {
  const { pathname } = useLocation();
  const hub = useRuns(bid.id, (signal) => aiHubApi.drafts(bid.id, signal));
  const stuck = useQuery(`stuck:${bid.id}`, async (signal) => {
    const page = await hubApi.list(1, signal, 100);
    return page.data.find((h) => h.bid.id === bid.id)?.stuck ?? 0;
  });
  if (!hub.loaded) return hub.error ? <Alert>{hub.error}</Alert> : <p role="status">Đang tải hồ sơ…</p>;
  const row = { bid, drafts: hub.runs, stuck: stuck.data ?? 0 };
  const base = `/bids/${bid.id}`;
  const { tender } = bid;
  return (
    <>
      <PageHeader
        title={tender.name}
        code={`${tender.code} · ${tender.investor} · ${formatMoney(tender.estimatedPrice)}`}
        action={<Tag tone={stageOf(row).tone}>{stageOf(row).name}</Tag>}
      />
      <NextStepBar {...nextStepOf(row)} />
      <BidAlert bidId={bid.id} />
      <TabLinks
        label="Phần của gói thầu"
        tabs={TABS.map((t) => ({
          to: base + t.path,
          icon: t.icon,
          label: t.label,
          active: pathname === base + t.path,
        }))}
      />
      <Outlet context={{ row, reload }} />
    </>
  );
}

/** Khung chung của một gói dự thầu: tiêu đề, việc tiếp theo và 8 tab. Nội dung tab là route con. */
export function BidWorkspaceScreen() {
  const { bidId = '' } = useParams();
  const { data, error, reload } = useQuery(`workspace|${bidId}`, companyBids);
  const bid = data?.find((b) => b.id === bidId);
  if (bid?.status === 'SAVED') return <Navigate to={`/tenders/${bid.tender.id}/assessment`} replace />;
  return (
    <>
      <BackLink to="/bids">Quản lý dự thầu</BackLink>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang tải gói dự thầu…</p>}
      {data && !bid && <p>Không tìm thấy gói dự thầu này.</p>}
      {bid && <Frame key={bid.id} bid={bid} reload={reload} />}
    </>
  );
}
