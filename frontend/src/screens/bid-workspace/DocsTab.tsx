import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { DataTable, type Column } from '@/components/DataTable';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { AGENT_STATES, tasksOf, type Task } from '@/lib/agents';
import { dossierItemApi } from '@/lib/dossierItems';
import { hubLink } from '@/lib/hubs';
import { useQuery } from '@/lib/useQuery';
import { useBid } from './bidOutlet';

/** Tab Tài liệu: bản agent soạn và tệp đã đính vào hồ sơ. */
export function DocsTab() {
  const { row } = useBid();
  const { id } = row.bid;
  const { data: items, error } = useQuery(`docs|${id}`, (signal) => dossierItemApi.list(id, signal));
  const files = (items ?? []).flatMap((i) => i.files.map((f) => ({ ...f, item: i.name })));
  const columns: Column<Task>[] = [
    {
      key: 'title',
      header: 'Tài liệu',
      cell: (t) => (
        <Link to={hubLink(id, { tab: 'docs', doc: t.kind })} className="text-primary font-semibold">
          {t.title}
        </Link>
      ),
    },
    { key: 'agent', align: 'center', header: 'Agent soạn', cell: (t) => t.agent },
    {
      key: 'runs',
      header: 'Số phiên bản',
      cell: (t) => t.runs.length,
      align: 'count',
    },
    {
      key: 'state',
      align: 'center',
      header: 'Trạng thái',
      cell: (t) => <Tag tone={AGENT_STATES[t.state].tone}>{AGENT_STATES[t.state].label}</Tag>,
    },
  ];
  return (
    <>
      <Panel title="Tài liệu agent soạn">
        <DataTable caption="Tài liệu agent soạn" columns={columns} rows={tasksOf(row.drafts)} rowKey={(t) => t.kind} />
      </Panel>
      <Panel title="Tệp đính kèm">
        {error && <Alert>{error}</Alert>}
        {items && files.length === 0 && <p className="text-muted">Chưa có tệp nào được đính vào hồ sơ.</p>}
        <ul className="divide-line grid divide-y">
          {files.map((f) => (
            <li key={f.id} className="flex flex-wrap justify-between gap-2 py-2">
              <span className="font-semibold wrap-break-word">{f.fileName}</span>
              <span className="text-muted">{f.item}</span>
            </li>
          ))}
        </ul>
      </Panel>
    </>
  );
}
