import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { DataTable, type Column } from '@/components/DataTable';
import { DownloadButton } from '@/components/DownloadButton';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { fileApi, type CapabilityFile } from '@/lib/capabilities';
import { formatDateTime } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { UploadForm } from './UploadForm';

const decimal = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 });
const formatSize = (bytes: number) =>
  bytes < 1024 * 1024 ? `${decimal.format(bytes / 1024)} KB` : `${decimal.format(bytes / 1024 / 1024)} MB`;

export function FilesPanel() {
  const { data, error, reload } = useQuery('files', fileApi.list);
  // Đổi key để xóa ô chọn file sau khi tải lên xong.
  const [uploads, setUploads] = useState(0);

  function uploaded() {
    setUploads((n) => n + 1);
    reload();
  }

  return (
    <>
      <Panel title="Tải giấy tờ lên">
        <UploadForm key={uploads} onUploaded={uploaded} />
      </Panel>
      <Panel title="File minh chứng">
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải danh sách file…
          </p>
        )}
        {data?.length === 0 && (
          <EmptyState title="Chưa có file nào" description="Tải giấy tờ lên để làm minh chứng cho chỉ số." />
        )}
        {data && data.length > 0 && <FileTable rows={data} onRemoved={reload} />}
      </Panel>
    </>
  );
}

function FileTable({ rows, onRemoved }: { rows: CapabilityFile[]; onRemoved: () => void }) {
  const { pending, error, run } = useAction();

  async function remove(id: string) {
    if (await run(() => fileApi.remove(id))) onRemoved();
  }

  const columns: Column<CapabilityFile>[] = [
    { key: 'name', header: 'Tên file', cell: (f) => <span className="font-semibold wrap-anywhere">{f.fileName}</span> },
    { key: 'size', header: 'Dung lượng', align: 'right', cell: (f) => formatSize(f.sizeBytes) },
    { key: 'uploaded', header: 'Tải lên lúc', align: 'right', cell: (f) => formatDateTime(f.uploadedAt) },
    {
      key: 'actions',
      header: 'Thao tác',
      cell: (f) => (
        <div className="flex flex-wrap items-start gap-2">
          <DownloadButton fileName={f.fileName} label="Tải về" load={() => fileApi.content(f.id)} />
          <ConfirmButton
            label={`Xóa ${f.fileName}`}
            question={`Xóa “${f.fileName}”? Việc này không hoàn tác được.`}
            busy={pending}
            onConfirm={() => void remove(f.id)}
          >
            Xóa
          </ConfirmButton>
        </div>
      ),
    },
  ];

  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <DataTable caption="File minh chứng" columns={columns} rows={rows} rowKey={(f) => f.id} />
    </div>
  );
}
