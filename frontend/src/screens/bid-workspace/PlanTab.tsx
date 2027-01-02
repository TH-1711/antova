import { Alert } from '@/components/Alert';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { AGENT_STATES, tasksOf } from '@/lib/agents';
import { departmentApi } from '@/lib/departments';
import { dossierItemApi, type DossierItem } from '@/lib/dossierItems';
import { useQuery } from '@/lib/useQuery';
import { useBid } from './bidOutlet';

const KINDS = {
  TEXT: 'Văn bản',
  FILE: 'Tệp đính kèm',
  MIXED: 'Văn bản và tệp',
  PRICE: 'Giá',
} as const;

/** Tab Kế hoạch: từng mục hồ sơ, phòng nào lo và đang tới đâu. */
export function PlanTab() {
  const { row } = useBid();
  const { id } = row.bid;
  const { data, error } = useQuery(`plan|${id}`, async (signal) => {
    const [items, departments] = await Promise.all([dossierItemApi.list(id, signal), departmentApi.list(signal)]);
    return {
      items: items.filter((i) => !i.removedReason),
      names: new Map(departments.map((d) => [d.code, d.name])),
    };
  });
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải kế hoạch…</p>;

  const tasks = tasksOf(row.drafts);
  const stateOf = (item: DossierItem) => {
    const task = tasks.find((t) => t.kind === item.draftKind);
    if (task) return <Tag tone={AGENT_STATES[task.state].tone}>{AGENT_STATES[task.state].label}</Tag>;
    if (item.files.length > 0) return <Tag tone="success">Đã có tệp</Tag>;
    return <Tag tone="neutral">Chưa có</Tag>;
  };
  const columns: Column<DossierItem>[] = [
    {
      key: 'name',
      header: 'Mục hồ sơ',
      cell: (i) => <span className="font-semibold">{i.name}</span>,
    },
    {
      key: 'dept', align: 'center',
      header: 'Phòng phụ trách',
      cell: (i) => data.names.get(i.departmentCode ?? '') ?? '—',
    },
    { key: 'kind', align: 'center', header: 'Loại', cell: (i) => KINDS[i.kind] },
    {
      key: 'required', align: 'center',
      header: 'Bắt buộc',
      cell: (i) => (i.required ? 'Có' : 'Không'),
    },
    { key: 'state', align: 'center', header: 'Tình trạng', cell: stateOf },
  ];
  return (
    <Panel title="Kế hoạch chuẩn bị">
      {data.items.length === 0 ? (
        <EmptyState title="Gói này chưa có danh mục hồ sơ" />
      ) : (
        <DataTable caption="Kế hoạch chuẩn bị" columns={columns} rows={data.items} rowKey={(i) => i.id} />
      )}
    </Panel>
  );
}
