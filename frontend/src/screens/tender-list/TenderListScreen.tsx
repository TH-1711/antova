import { Link, useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import { api, type Tender } from '@/lib/api';
import { daysLeft, formatDateTime, formatMoney } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';

const CATEGORIES = [
  { value: '', label: 'Tất cả lĩnh vực' },
  ...['Phần mềm', 'Thiết bị', 'Dịch vụ', 'Xây lắp'].map((c) => ({ value: c, label: c })),
];

const COLUMNS: Column<Tender>[] = [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: (t) => (
      <>
        <Link to={`/tenders/${t.id}`} className="text-primary font-semibold hover:underline">
          {t.name}
        </Link>
        <p className="text-muted text-sm">{t.code}</p>
      </>
    ),
  },
  { key: 'investor', header: 'Chủ đầu tư', cell: (t) => t.investor },
  { key: 'category', header: 'Lĩnh vực', cell: (t) => t.category },
  { key: 'price', header: 'Giá gói', align: 'right', cell: (t) => formatMoney(t.estimatedPrice) },
  {
    key: 'closing',
    header: 'Đóng thầu',
    align: 'right',
    cell: (t) => (
      <>
        {formatDateTime(t.closingAt)}
        <p className="text-muted text-sm">{daysLeft(t.closingAt)}</p>
      </>
    ),
  },
];

export function TenderListScreen() {
  // Bộ lọc nằm trên URL để tải lại hoặc bấm quay về vẫn giữ nguyên.
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const category = params.get('category') ?? '';
  const page = Math.max(1, Number(params.get('page')) || 1);
  const { data, error, loading, reload } = useQuery(`${q}|${category}|${page}`, (signal) =>
    api.tenders({ q, category, page }, signal),
  );

  function update(next: { q?: string; category?: string; page?: number }) {
    const merged = { q, category, page: 1, ...next };
    setParams(
      Object.entries(merged)
        .filter(([key, value]) => value && !(key === 'page' && value === 1))
        .map(([key, value]): [string, string] => [key, String(value)]),
    );
  }

  return (
    <>
      <PageHeader title="Thông tin thầu" description="Sắp xếp theo hạn đóng thầu, gói đóng sớm nhất ở trên." />
      <Panel>
        <form
          key={q}
          role="search"
          className="mb-4 grid items-end gap-3 sm:grid-cols-[1fr_14rem_auto]"
          onSubmit={(e) => {
            e.preventDefault();
            update({ q: String(new FormData(e.currentTarget).get('q')).trim() });
          }}
        >
          <TextField label="Tìm gói thầu" name="q" type="search" defaultValue={q} maxLength={200} placeholder="Mã, tên gói, chủ đầu tư" />
          <SelectField
            label="Lĩnh vực"
            options={CATEGORIES}
            value={category}
            onChange={(e) => update({ category: e.target.value })}
          />
          <Button type="submit">Tìm</Button>
        </form>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải gói thầu…
          </p>
        )}
        {data && data.data.length === 0 && (
          <EmptyState
            title="Không có gói thầu phù hợp"
            action={(q || category) && <Button onClick={() => setParams({})}>Xóa bộ lọc</Button>}
          />
        )}
        {data && data.data.length > 0 && (
          <div aria-busy={loading} className="aria-busy:opacity-60">
            <DataTable caption="Danh sách gói thầu" columns={COLUMNS} rows={data.data} rowKey={(t) => t.id} />
            <Pagination page={data.meta.page} totalPages={data.meta.totalPages} onChange={(p) => update({ page: p })} />
          </div>
        )}
      </Panel>
    </>
  );
}
