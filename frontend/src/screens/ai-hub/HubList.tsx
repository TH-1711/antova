import { useState } from 'react';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import { AgentWorkload } from './AgentWorkload';
import { HubTable } from './HubTable';
import { HUB_STATES, hubState, tasksOf } from '@/lib/agents';
import { useHubs, type Hub } from './useHubs';

const OPTIONS = [
  { value: '', label: 'Tất cả trạng thái' },
  ...Object.entries(HUB_STATES).map(([value, { label }]) => ({ value, label })),
];

function matches({ bid, drafts }: Hub, keyword: string, state: string) {
  const text = `${bid.tender.code} ${bid.tender.name} ${bid.tender.investor}`.toLocaleLowerCase('vi');
  return text.includes(keyword.trim().toLocaleLowerCase('vi')) && (!state || hubState(drafts) === state);
}

/** Một dòng tóm tắt thay cho thẻ số liệu: chỉ nêu việc đang chờ người. */
function summary(hubs: Hub[]) {
  // Đếm theo tài liệu, vì một hub vừa có mục chờ duyệt vừa có mục cần sửa.
  const states = hubs.flatMap((h) => tasksOf(h.drafts).map((t) => t.state));
  const count = (...wanted: string[]) => states.filter((s) => wanted.includes(s)).length;
  return `${hubs.length} hub · ${count('WAITING')} tài liệu chờ phê duyệt · ${count('REJECTED', 'FAILED')} cần xử lý lại`;
}

function Portfolio({ hubs, onReload }: { hubs: Hub[]; onReload: () => void }) {
  const [keyword, setKeyword] = useState('');
  const [state, setState] = useState('');
  const rows = hubs.filter((h) => matches(h, keyword, state));
  const mock = hubs.some((h) => h.drafts.some((d) => d.aiMode === 'MOCK'));
  return (
    <>
      <AgentWorkload hubs={hubs} />
      <Panel>
        <div className="grid gap-3">
          <div className="grid items-end gap-3 sm:grid-cols-[minmax(0,1fr)_14rem_auto]">
            <TextField
              label="Tìm hub"
              placeholder="Mã, tên gói, chủ đầu tư"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
            />
            <SelectField label="Trạng thái" value={state} onChange={(e) => setState(e.target.value)} options={OPTIONS} />
            <Button onClick={onReload}>Tải lại</Button>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <p role="status" className="text-muted">
              {summary(hubs)}
            </p>
            <AiModeTag mode={mock ? 'MOCK' : null} />
          </div>
          {rows.length > 0 ? <HubTable rows={rows} /> : <EmptyState title="Không có hub nào khớp bộ lọc" />}
        </div>
      </Panel>
    </>
  );
}

function Content() {
  const { data, error, reload } = useHubs();
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải danh mục AI Hub…
      </p>
    );
  }
  if (data.length === 0) {
    return (
      <Panel>
        <EmptyState
          title="Chưa có hub nào"
          description="Mỗi gói đang dự thầu có một hub. Thêm gói vào dự thầu để bắt đầu."
          action={<LinkButton to="/tenders">Đến Thông tin thầu</LinkButton>}
        />
      </Panel>
    );
  }
  return <Portfolio hubs={data} onReload={reload} />;
}

export function HubList() {
  return (
    <>
      <PageHeader
        title="AI Hub"
        description="Mỗi gói đang dự thầu có một đội agent soạn hồ sơ. Bạn duyệt trước khi dùng."
      />
      <Content />
    </>
  );
}
