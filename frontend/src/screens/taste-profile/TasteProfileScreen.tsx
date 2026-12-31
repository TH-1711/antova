import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { tasteApi } from '@/lib/matching';
import { useQuery } from '@/lib/useQuery';
import { TasteForm } from './TasteForm';

export function TasteProfileScreen() {
  const { data, error, reload } = useQuery('taste', tasteApi.get);

  return (
    <>
      <BackLink to="/tenders">Thông tin thầu</BackLink>
      <PageHeader
        title="Khẩu vị gói thầu"
        description="Danh sách gói thầu lọc và xếp theo các tiêu chí này. Bỏ trống nghĩa là không giới hạn."
        action={<Tag tone="warning">Dữ liệu mẫu: chỉ lưu trên trình duyệt này</Tag>}
      />
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang tải khẩu vị…</p>}
      {data && (
        <Panel>
          <TasteForm profile={data} />
        </Panel>
      )}
    </>
  );
}
