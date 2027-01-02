import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { DeptIcon } from '@/components/DeptIcon';
import type { IconName } from '@/components/Icon';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { useSession, type Role } from '@/lib/session';
import { AgentEditor } from './AgentEditor';
import { KnowledgePanel } from './KnowledgePanel';
import { ownerOptions, useBuilder } from './useBuilder';

function Content({ role }: { role?: Role }) {
  const [params, setParams] = useSearchParams();
  const { data, error, reload } = useBuilder();
  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải cấu hình agent…
      </p>
    );
  }
  // Chưa chọn phòng thì mở phòng đầu tiên mình sửa được.
  const agent =
    data.agents.find((a) => a.departmentId === params.get('dept')) ??
    data.agents.find((a) => a.editable) ??
    data.agents[0];
  if (!agent) return <Panel>Chưa có phòng ban nào.</Panel>;
  return (
    <>
      <Panel>
        <div className="flex items-end gap-3">
          <DeptIcon code={agent.departmentCode} icon={agent.icon as IconName} />
          <div className="min-w-0 flex-1 sm:max-w-sm">
            <SelectField
              label="Phòng ban"
              value={agent.departmentId}
              onChange={(e) => setParams({ dept: e.target.value })}
              options={data.agents.map((a) => ({
                value: a.departmentId,
                label: a.departmentActive ? a.departmentName : `${a.departmentName} (đã tắt)`,
              }))}
            />
          </div>
        </div>
      </Panel>
      {error && <Alert>{error}</Alert>}
      <AgentEditor
        key={agent.departmentId}
        agent={agent}
        owners={ownerOptions(agent, data.members)}
        onSaved={reload}
      />
      {/* Trưởng phòng và Bid Manager sửa được agent; nhân viên phòng khác bị máy chủ từ chối. */}
      {(role === 'ADMIN' || agent.editable) && (
        <KnowledgePanel key={`kb:${agent.departmentId}`} departmentId={agent.departmentId} />
      )}
    </>
  );
}

export function AgentBuilderScreen() {
  const role = useSession()?.user.role;
  return (
    <>
      <BackLink to="/ai-hub">AI Hub</BackLink>
      <PageHeader
        title="Thư viện mẫu agent"
        description="Cấu hình mẫu của từng phòng. Tạo Hub thì chép ra bản riêng, sửa mẫu không đổi Hub đã tạo."
      />
      <Content role={role} />
    </>
  );
}
