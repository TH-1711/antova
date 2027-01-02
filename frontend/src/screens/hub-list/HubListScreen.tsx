import { fold } from '@/lib/format';
import { useState } from 'react';
import { Navigate, useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { Panel } from '@/components/Panel';
import { hubApi, hubLink, hubStateOf, type HubSummary } from '@/lib/hubs';
import { useSession } from '@/lib/session';
import { useQuery } from '@/lib/useQuery';
import { HubTable } from './HubTable';

const FILTERS = [
  { key: '', label: 'Tất cả', icon: 'list' as const },
  { key: 'running', label: 'Đang chạy', icon: 'clock' as const },
  { key: 'action', label: 'Cần xử lý', icon: 'alert' as const },
  { key: 'draft', label: 'Chưa tạo Hub', icon: 'network' as const },
  { key: 'handed', label: 'Đã bàn giao', icon: 'check' as const },
] as const;

const inGroup = (key: string) => (hub: HubSummary) => !key || hubStateOf(hub) === key;

function matches(hub: HubSummary, term: string) {
  return fold(`${hub.bid.tender.name} ${hub.bid.tender.code}`).includes(fold(term.trim()));
}

function Board({ hubs, admin }: { hubs: readonly HubSummary[]; admin: boolean }) {
  const [params] = useSearchParams();
  const [term, setTerm] = useState('');
  const active = FILTERS.find((f) => f.key === (params.get('status') ?? ''))?.key ?? '';
  const rows = hubs.filter(inGroup(active)).filter((h) => matches(h, term));
  return (
    <Panel
      tabs={
        <TabLinks
          label="Lọc Hub"
          variant="inset"
          tabs={FILTERS.map((f) => ({
            to: f.key ? `/ai-hub?status=${f.key}` : '/ai-hub',
            icon: f.icon,
            label: `${f.label} (${hubs.filter(inGroup(f.key)).length})`,
            active: f.key === active,
          }))}
        />
      }
    >
      <div className="grid gap-3">
        <input
          type="search"
          aria-label="Tìm Hub theo tên hoặc mã gói"
          placeholder="Tìm Hub, mã gói"
          value={term}
          onChange={(e) => setTerm(e.target.value)}
          className="rounded-control border-control bg-surface min-h-10 w-full max-w-72 border px-3"
        />
        {rows.length === 0 ? <EmptyState title="Không có Hub phù hợp" /> : <HubTable rows={rows} admin={admin} />}
      </div>
    </Panel>
  );
}

function Content({ admin }: { admin: boolean }) {
  const { data, error, reload } = useQuery('hubs', (signal) => hubApi.list(1, signal, 100));

  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải danh sách Hub…
      </p>
    );
  }
  if (data.data.length === 0) {
    return (
      <Panel>
        <EmptyState
          title="Chưa có gói nào đang tham gia"
          description="Quyết định tham gia một gói thì gói đó có chỗ để tạo Hub."
          action={<LinkButton to="/bids">Đến Quản lý dự thầu</LinkButton>}
        />
      </Panel>
    );
  }
  return <Board hubs={data.data} admin={admin} />;
}

function oldLink(params: URLSearchParams) {
  const bidId = params.get('bid');
  if (!bidId) return null;
  const rest = Object.fromEntries([...params].filter(([name]) => name !== 'bid'));
  return <Navigate to={hubLink(bidId, rest)} replace />;
}

export function HubListScreen() {
  const [params] = useSearchParams();
  const admin = useSession()?.user.role === 'ADMIN';
  return (
    oldLink(params) ?? (
      <>
        <PageHeader
          title="AI Hub"
          description="Mỗi gói thầu một đội agent riêng."
          action={
            <div className="flex flex-wrap gap-2">
              <LinkButton to="/ai-hub/ask">Hỏi phòng ban</LinkButton>
              <LinkButton to="/ai-hub/agents">Thư viện mẫu</LinkButton>
              {admin && (
                <LinkButton to="/ai-hub/new" variant="primary">
                  Tạo Hub
                </LinkButton>
              )}
            </div>
          }
        />
        <Content admin={admin} />
      </>
    )
  );
}
