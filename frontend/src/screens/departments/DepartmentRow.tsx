import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { departmentApi, type Department, type Member } from '@/lib/departments';
import { useAction } from '@/lib/useAction';

type Props = { department: Department; people: Member[]; onSaved: () => void };

export function DepartmentRow({ department, people, onSaved }: Props) {
  const { pending, error, run } = useAction();
  const lead = people.find((p) => p.role === 'LEAD');
  const toggle = () =>
    run(async () => {
      await departmentApi.update(department.id, { name: department.name, active: !department.active });
      onSaved();
    });

  return (
    <li className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0">
      <div className="min-w-0">
        <p className="font-semibold wrap-break-word">{department.name}</p>
        <p className="text-muted text-sm">
          {lead ? `Trưởng phòng: ${lead.fullName}` : 'Chưa có trưởng phòng'} · {people.length} người
        </p>
        {error && <p className="text-danger text-sm">{error}</p>}
      </div>
      <div className="flex items-center gap-3">
        <Tag tone={department.active ? 'success' : 'neutral'}>{department.active ? 'Đang bật' : 'Đang tắt'}</Tag>
        <Button busy={pending} onClick={toggle} aria-label={`${department.active ? 'Tắt' : 'Bật'} ${department.name}`}>
          {department.active ? 'Tắt' : 'Bật'}
        </Button>
      </div>
    </li>
  );
}
