import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { riskApi } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';
import { LossCaseForm } from './LossCaseForm';
import { LossCaseTable } from './LossCaseTable';

export function LossCasesPanel() {
  const [adding, setAdding] = useState(false);
  const [page, setPage] = useState(1);
  const [saved, setSaved] = useState(false);
  const { data, error, reload } = useQuery(String(page), (signal) => riskApi.lossCases(page, signal));

  function refresh() {
    setAdding(false);
    setPage(1);
    reload();
  }

  return (
    <Panel title="Ca trượt thầu cũ" action={!adding && <Button onClick={() => setAdding(true)}>Thêm ca trượt</Button>}>
      <div className="grid gap-6">
        {adding && (
          <LossCaseForm
            onSaved={() => {
              setSaved(true);
              refresh();
            }}
            onCancel={() => setAdding(false)}
          />
        )}
        <p role="status" className="text-success font-semibold empty:hidden">
          {saved && !adding ? 'Đã lưu ca trượt.' : ''}
        </p>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải ca trượt thầu…
          </p>
        )}
        {data?.data.length === 0 && (
          <EmptyState title="Chưa có ca trượt nào" description="Thêm ca trượt của công ty để AI có cái so sánh." />
        )}
        {data && data.data.length > 0 && (
          <div>
            <LossCaseTable rows={data.data} onRemoved={refresh} />
            <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={setPage} />
          </div>
        )}
      </div>
    </Panel>
  );
}
