import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { useSession } from '@/lib/session';
import { templateApi } from '@/lib/templates';
import { useQuery } from '@/lib/useQuery';
import { TemplateItem } from './TemplateItem';

/** Mẫu kiểm của công ty, mới nhất trước. Mẫu được duyệt vào gói của lĩnh vực. */
export function TemplatesPanel() {
  const [page, setPage] = useState(1);
  const canReview = useSession()?.user.role === 'ADMIN';
  const { data, error, reload } = useQuery(String(page), (signal) => templateApi.list(page, signal));

  return (
    <Panel title="Mẫu kiểm">
      <div className="grid gap-4">
        {!canReview && <p className="text-muted">Chỉ quản trị viên của công ty duyệt được mẫu.</p>}
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải mẫu kiểm…
          </p>
        )}
        {data?.data.length === 0 && (
          <EmptyState title="Chưa có mẫu kiểm nào" description="Mở một ca ở Kho ca trượt rồi bấm Soạn mẫu." />
        )}
        {data && data.data.length > 0 && (
          <div>
            <ul aria-label="Mẫu kiểm" className="divide-line border-line grid divide-y border-t">
              {data.data.map((t) => (
                <TemplateItem key={t.id} template={t} canReview={canReview} onChanged={reload} />
              ))}
            </ul>
            <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={setPage} />
          </div>
        )}
      </div>
    </Panel>
  );
}
