import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TabLinks } from '@/components/TabLinks';
import { aiHubApi } from '@/lib/aiHub';
import { BID_STATUS } from '@/lib/bids';
import { awaitingDecision, companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { riskApi } from '@/lib/risks';
import { DeadlineReminders } from './DeadlineReminders';
import { InterestList } from './InterestList';
import { PortfolioTable } from './PortfolioTable';
import type { Execution } from '@/lib/bidStage';
import { hubApi, stuckOf } from '@/lib/hubs';

const RANKS = { SAVED: 0, PREPARING: 0, SUBMITTED: 1, WON: 2, LOST: 2 };

/** Chỉ gói đã quyết định tham gia. Đang soạn đứng trước, gói đóng sớm ở trên. */
async function loadPortfolio(signal: AbortSignal): Promise<Execution[]> {
  const joined = (await companyBids(signal))
    .filter((b) => b.status !== 'SAVED')
    .sort((a, b) => RANKS[a.status] - RANKS[b.status] || a.tender.closingAt.localeCompare(b.tender.closingAt));
  const hubs = await hubApi.list(1, signal, 100);
  const stuck = new Map(hubs.data.map((h) => [h.bid.id, h.stuck]));
  return Promise.all(
    joined.map(async (bid) => ({ bid, drafts: await aiHubApi.drafts(bid.id, signal), stuck: stuck.get(bid.id) ?? 0 })),
  );
}

function Stats({ rows }: { rows: Execution[] }) {
  const items = [
    { label: 'Đang thực hiện', value: rows.filter((r) => r.bid.status === 'PREPARING').length },
    { label: 'Có blocker', value: rows.filter((r) => stuckOf(r) > 0).length },
    { label: 'Chờ kết quả', value: rows.filter((r) => r.bid.status === 'SUBMITTED').length },
    { label: 'Trúng thầu', value: rows.filter((r) => r.bid.status === 'WON').length },
  ];
  return (
    <ul className="grid grid-cols-2 gap-3 lg:grid-cols-4">
      {items.map((s) => (
        <li key={s.label} className="rounded-panel border-line bg-surface flex items-baseline gap-3 border px-4 py-2">
          <span className="text-2xl font-semibold tabular-nums">{s.value}</span>
          <span className="text-muted">{s.label}</span>
        </li>
      ))}
    </ul>
  );
}

function Portfolio({ rows }: { rows: Execution[] }) {
  const [status, setStatus] = useState('');
  const shown = rows.filter((r) => !status || r.bid.status === status);
  // Đếm lỗi thì bảng vẫn dùng được, cột Risk Radar chỉ còn liên kết.
  const counts = useQuery('loss-case-counts', (signal) => riskApi.lossCaseCounts(signal));
  const similar = counts.data && new Map(counts.data.map((c) => [c.category, c.count]));
  const joined = (['PREPARING', 'SUBMITTED', 'WON', 'LOST'] as const).map((s) => ({ value: s, label: BID_STATUS[s].label }));
  const options = [{ value: '', label: 'Tất cả gói thầu' }, ...joined];
  return (
    <>
      <Stats rows={rows} />
      <Panel>
        <div className="grid gap-3">
          <div className="max-w-64">
            <SelectField label="Trạng thái" value={status} onChange={(e) => setStatus(e.target.value)} options={options} />
          </div>
          {shown.length > 0 ? <PortfolioTable rows={shown} similar={similar} /> : <EmptyState title="Không có gói nào ở trạng thái này" />}
        </div>
      </Panel>
    </>
  );
}

function Content({ version }: { version: number }) {
  const { data, error, reload } = useQuery(`portfolio|${version}`, loadPortfolio);
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải gói dự thầu…
      </p>
    );
  }
  if (data.length === 0) {
    return (
      <Panel>
        <EmptyState
          title="Chưa có gói nào được quyết định tham gia"
          action={<LinkButton to="/bids?view=interest">Xem gói đang quan tâm</LinkButton>}
        />
      </Panel>
    );
  }
  return <Portfolio rows={data} />;
}

function Tabs({ interested, count }: { interested: boolean; count?: number }) {
  return (
    <TabLinks
      label="Nhóm gói dự thầu"
      tabs={[
        { to: '/bids', label: 'Đã tham gia', active: !interested },
        {
          to: '/bids?view=interest',
          label: count === undefined ? 'Quan tâm' : `Quan tâm (${count})`,
          active: interested,
        },
      ]}
    />
  );
}

export function BidManagementScreen() {
  const [params] = useSearchParams();
  const interested = params.get('view') === 'interest';
  // Tăng sau mỗi lần GO để tab Đã tham gia tải lại.
  const [version, setVersion] = useState(0);
  const saved = useQuery('interest', async (signal) => awaitingDecision(await companyBids(signal)));
  const changed = () => {
    setVersion((n) => n + 1);
    saved.reload();
  };
  return (
    <>
      <PageHeader title="Quản lý dự thầu" description="Gói đang quan tâm, tiến độ hồ sơ và kết quả dự thầu." />
      <DeadlineReminders />
      <Tabs interested={interested} count={saved.data?.length} />
      {interested ? (
        <InterestList bids={saved.data} error={saved.error} onChanged={changed} />
      ) : (
        <Content version={version} />
      )}
    </>
  );
}
