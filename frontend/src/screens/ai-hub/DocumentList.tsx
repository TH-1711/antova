import { ActionLink } from '@/components/ActionLink';
import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { Icon } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { hubLink } from '@/lib/hubs';
import { AGENT_ACTIONS, AGENT_STATES, tasksOf, type Task } from '@/lib/agents';

const versionsOf = (t: Task) => t.runs.filter((d) => d.status === 'DONE');

function columns(bidId: string): Column<Task>[] {
  const open = (t: Task) => hubLink(bidId, { tab: 'docs', doc: t.kind });
  return [
    {
      key: 'name',
      header: 'Tài liệu',
      cell: (t) => (
        <Link to={open(t)} className="hover:text-primary flex items-center gap-3 font-semibold">
          <span className="bg-wash text-primary rounded-control grid size-9 shrink-0 place-items-center">
            <Icon name="file" />
          </span>
          {t.title}
        </Link>
      ),
    },
    { key: 'agent', align: 'center', header: 'Phòng đóng góp', cell: (t) => t.agent },
    { key: 'version', align: 'center', header: 'Phiên bản', cell: (t) => versionsOf(t).length || '—' },
    {
      key: 'state',
      align: 'center',
      header: 'Trạng thái',
      cell: (t) => <Tag tone={AGENT_STATES[t.state].tone}>{AGENT_STATES[t.state].label}</Tag>,
    },
    {
      key: 'updated',
      align: 'center',
      header: 'Cập nhật',
      cell: (t) => (versionsOf(t)[0] ? formatDateTime(versionsOf(t)[0]?.createdAt ?? '') : '—'),
    },
    {
      key: 'next',
      header: 'Việc tiếp theo',
      cell: (t) => (
        <ActionLink to={open(t)} icon="open">
          {AGENT_ACTIONS[t.state]}
        </ActionLink>
      ),
    },
  ];
}

/** Toàn bộ hồ sơ dự thầu, ghép từ kết quả task đã duyệt. */
export function DocumentList({ bid, drafts }: { bid: Bid; drafts: Draft[] }) {
  const tasks = tasksOf(drafts);
  const approved = tasks.filter((t) => t.state === 'APPROVED').length;
  return (
    <Panel title={`Bộ hồ sơ dự thầu · ${approved}/${tasks.length} đã phê duyệt`}>
      <DataTable caption="Tài liệu của bộ hồ sơ" columns={columns(bid.id)} rows={tasks} rowKey={(t) => t.kind} />
      <p className="text-muted border-line mt-3 border-t pt-3">
        File giấy tờ của công ty nằm ở Năng lực công ty, mục File minh chứng, không nằm trong danh sách này.{' '}
        <ActionLink to={`/tenders/${bid.tender.id}/dossier`} icon="list">
          Xem bảng đối chiếu hồ sơ
        </ActionLink>
      </p>
    </Panel>
  );
}
