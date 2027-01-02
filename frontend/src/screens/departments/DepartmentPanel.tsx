import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { TextField } from '@/components/TextField';
import { departmentApi, type Department, type Member } from '@/lib/departments';
import { useSubmit } from '@/lib/useSubmit';
import { DepartmentRow } from './DepartmentRow';

type Props = { departments: Department[]; members: Member[]; onSaved: () => void };

function AddDepartment({ onSaved }: { onSaved: () => void }) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await departmentApi.create(String(form.get('name')));
    onSaved();
  });
  return (
    <form onSubmit={onSubmit} className="border-line mt-3 flex flex-wrap items-end gap-3 border-t pt-3">
      <TextField label="Thêm phòng" name="name" className="min-w-0 grow" error={fields.name ?? (error || undefined)} />
      <Button type="submit" busy={pending} busyLabel="Đang thêm…">
        Thêm
      </Button>
    </form>
  );
}

export function DepartmentPanel({ departments, members, onSaved }: Props) {
  return (
    <Panel title="Danh sách phòng" icon="building">
      <ul className="divide-line divide-y">
        {departments.map((department) => (
          <DepartmentRow
            key={department.id}
            department={department}
            people={members.filter((m) => m.departmentId === department.id)}
            onSaved={onSaved}
          />
        ))}
      </ul>
      <AddDepartment onSaved={onSaved} />
    </Panel>
  );
}
