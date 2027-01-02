import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { approvalsApi } from '@/lib/approvalsApi';
import { decisionApi } from '@/lib/decisions';
import { formatDateTime } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { useBid } from './bidOutlet';

const CHOICES = {
  GO: 'Quyết định tham gia',
  NO_GO: 'Quyết định không tham gia',
  UNDO: 'Rút lại quyết định',
} as const;

/** Tab Lịch sử: quyết định, lượt duyệt và lượt khóa hồ sơ, mới nhất trước. */
export function HistoryTab() {
  const { bid } = useBid().row;
  const { data, error } = useQuery(`history|${bid.id}|${bid.status}`, async (signal) => {
    const [decisions, approvals, locks] = await Promise.all([
      decisionApi.log(bid.tender.id, signal),
      approvalsApi.list(bid.id, signal),
      approvalsApi.locks(bid.id, signal),
    ]);
    return [
      ...decisions.map((d) => ({
        id: d.id,
        at: d.createdAt,
        text: CHOICES[d.choice],
        note: d.reason,
      })),
      ...approvals.map((a) => ({
        id: a.id,
        at: a.approvedAt,
        text: `Duyệt cổng ${a.gate}`,
        note: a.valid ? null : 'Cần duyệt lại',
      })),
      ...locks.map((l) => ({
        id: l.id,
        at: l.lockedAt,
        text: `Khóa hồ sơ bản ${l.version}`,
        note: l.unlockReason && `Đã mở khóa: ${l.unlockReason}`,
      })),
    ].sort((a, b) => b.at.localeCompare(a.at));
  });
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải lịch sử…</p>;
  return (
    <Panel title="Lịch sử gói">
      {data.length === 0 && <EmptyState title="Chưa có hoạt động nào" />}
      <ol className="divide-line grid divide-y">
        {data.map((e) => (
          <li key={e.id} className="flex flex-wrap justify-between gap-2 py-2">
            <div className="grid">
              <span className="font-semibold">{e.text}</span>
              {e.note && <span className="text-muted">{e.note}</span>}
            </div>
            <span className="text-muted tabular-nums">{formatDateTime(e.at)}</span>
          </li>
        ))}
      </ol>
    </Panel>
  );
}
