import { useState } from 'react';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { Tag } from '@/components/Tag';
import { departmentApi, ROLE_LABELS, type Department, type Member } from '@/lib/departments';
import type { Role } from '@/lib/session';
import { useSubmit } from '@/lib/useSubmit';

type Props = { member: Member; departments: Department[]; onSaved: () => void };

const ROLE_OPTIONS = (['STAFF', 'LEAD'] as const).map((value) => ({ value, label: ROLE_LABELS[value] }));

/** Phòng đang tắt chỉ còn hiện với người đang thuộc phòng đó. */
function departmentOptions(departments: Department[], current: string | null) {
  const shown = departments.filter((d) => d.active || d.id === current);
  return [{ value: '', label: 'Chưa xếp phòng' }, ...shown.map((d) => ({ value: d.id, label: d.name }))];
}

function Assignment({ member, departments, onSaved }: Props) {
  const [saved, setSaved] = useState(false);
  const { pending, error, onSubmit } = useSubmit(async (form) => {
    setSaved(false);
    const departmentId = String(form.get('departmentId')) || null;
    await departmentApi.assign(member.id, { role: String(form.get('role')) as Role, departmentId });
    setSaved(true);
    onSaved();
  });
  return (
    <form onSubmit={onSubmit} className="grid w-full gap-2 sm:w-auto sm:grid-cols-[10rem_14rem_auto] sm:items-end">
      <SelectField label="Vai trò" name="role" defaultValue={member.role} options={ROLE_OPTIONS} />
      <SelectField
        label="Phòng"
        name="departmentId"
        defaultValue={member.departmentId ?? ''}
        options={departmentOptions(departments, member.departmentId)}
      />
      <Button type="submit" busy={pending} busyLabel="Đang lưu…">
        Lưu
      </Button>
      <p aria-live="polite" className={`text-sm sm:col-span-3 ${error ? 'text-danger' : 'text-muted'}`}>
        {error || (saved ? 'Đã lưu.' : '')}
      </p>
    </form>
  );
}

export function MemberRow(props: Props) {
  const { member } = props;
  return (
    <li className="flex flex-wrap items-start justify-between gap-3 py-3 first:pt-0 last:pb-0">
      <div className="min-w-0">
        <p className="font-semibold wrap-break-word">{member.fullName}</p>
        <p className="text-muted text-sm wrap-break-word">{member.email}</p>
      </div>
      {member.role === 'ADMIN' ? <Tag tone="info">{ROLE_LABELS.ADMIN}</Tag> : <Assignment {...props} />}
    </li>
  );
}
