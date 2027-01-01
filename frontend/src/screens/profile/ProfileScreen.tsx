import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DescriptionList } from '@/components/DescriptionList';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { api } from '@/lib/api';
import { useSession } from '@/lib/session';
import { useQuery } from '@/lib/useQuery';
import { InviteCodePanel } from './InviteCodePanel';

const ROLE_LABELS = { ADMIN: 'Quản trị viên', LEAD: 'Trưởng phòng', STAFF: 'Nhân viên' };

export function ProfileScreen() {
  const userId = useSession()?.user.id ?? '';
  const { data, error, reload } = useQuery(userId, api.me);

  return (
    <>
      <PageHeader title="Hồ sơ của bạn" />
      {error && <Alert action={<Button onClick={reload}>Thử lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang tải hồ sơ…</p>}
      {data && (
        <Panel title="Tài khoản">
          <DescriptionList
            items={[
              { term: 'Họ tên', value: data.fullName },
              { term: 'Email', value: data.email },
              { term: 'Công ty', value: data.companyName },
              { term: 'Vai trò', value: ROLE_LABELS[data.role] },
            ]}
          />
        </Panel>
      )}
      {data?.inviteCode && <InviteCodePanel code={data.inviteCode} />}
    </>
  );
}
