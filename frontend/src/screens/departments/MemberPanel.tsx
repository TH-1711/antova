import { Panel } from '@/components/Panel';
import type { Department, Member } from '@/lib/departments';
import { MemberRow } from './MemberRow';

type Props = { members: Member[]; departments: Department[]; onSaved: () => void };

export function MemberPanel({ members, departments, onSaved }: Props) {
  return (
    <Panel title="Thành viên" icon="users">
      {members.length === 1 && (
        <p className="text-muted mb-3 max-w-prose">
          Công ty mới chỉ có bạn. Gửi mã mời ở trang hồ sơ cho đồng nghiệp, rồi xếp họ vào phòng tại đây.
        </p>
      )}
      <ul className="divide-line divide-y">
        {members.map((member) => (
          <MemberRow key={member.id} member={member} departments={departments} onSaved={onSaved} />
        ))}
      </ul>
    </Panel>
  );
}
