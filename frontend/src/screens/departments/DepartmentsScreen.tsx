import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { PageHeader } from '@/components/PageHeader';
import { departmentApi } from '@/lib/departments';
import { useQuery } from '@/lib/useQuery';
import { DepartmentPanel } from './DepartmentPanel';
import { MemberPanel } from './MemberPanel';

export function DepartmentsScreen() {
  const departments = useQuery('departments', departmentApi.list);
  const members = useQuery('members', departmentApi.members);
  const error = departments.error ?? members.error;
  const retry = () => {
    departments.reload();
    members.reload();
  };

  return (
    <>
      <PageHeader title="Phòng ban" />
      {error && <Alert action={<Button onClick={retry}>Thử lại</Button>}>{error}</Alert>}
      {(!departments.data || !members.data) && !error && <p role="status">Đang tải phòng ban và thành viên…</p>}
      {departments.data && members.data && (
        <>
          <MemberPanel members={members.data} departments={departments.data} onSaved={members.reload} />
          <DepartmentPanel departments={departments.data} members={members.data} onSaved={departments.reload} />
        </>
      )}
    </>
  );
}
