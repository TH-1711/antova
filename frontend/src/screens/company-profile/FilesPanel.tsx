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
import { ExtractionPanel } from './ExtractionPanel';
import { UploadForm } from './UploadForm';
import { useExtraction } from './useExtraction';

const decimal = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 });
const formatSize = (bytes: number) =>
  bytes < 1024 * 1024 ? `${decimal.format(bytes / 1024)} KB` : `${decimal.format(bytes / 1024 / 1024)} MB`;

/** Khung chỉ số mở ở dưới bảng, cuộn tới để người bấm thấy ngay. */
const intoView = (node: HTMLDivElement | null) => node?.scrollIntoView({ block: 'nearest' });

export function FilesPanel() {
  const { data, error, reload } = useQuery('files', fileApi.list);
  // Đổi key để xóa ô chọn file sau khi tải lên xong.
  const [uploads, setUploads] = useState(0);
  const extraction = useExtraction();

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
        {data && data.length > 0 && (
          <FileTable rows={data} extracting={extraction.pending} onExtract={extraction.start} onRemoved={reload} />
        )}
      </Panel>
      {data?.some((f) => f.id === extraction.file?.id) && (
        <div key={extraction.run} ref={intoView}>
          <ExtractionPanel extraction={extraction} files={data} />
        </div>
      )}
    </>
  );
}

type TableProps = {
  rows: CapabilityFile[];
  extracting: boolean;
  onExtract: (file: CapabilityFile) => void;
  onRemoved: () => void;
};

function FileTable({ rows, extracting, onExtract, onRemoved }: TableProps) {
  const { pending, error, run } = useAction();

  async function remove(id: string) {
    if (await run(() => fileApi.remove(id))) onRemoved();
  }

  const columns: Column<CapabilityFile>[] = [
    { key: 'name', header: 'Tên file', cell: (f) => <span className="font-semibold wrap-anywhere">{f.fileName}</span> },
    { key: 'size', header: 'Dung lượng', align: 'right', cell: (f) => formatSize(f.sizeBytes) },
    { key: 'uploaded', header: 'Tải lên lúc', align: 'center', cell: (f) => formatDateTime(f.uploadedAt) },
    {
      key: 'actions',
      align: 'center',
      header: 'Thao tác',
      cell: (f) => (
        <div className="flex flex-wrap items-start gap-2">
          {f.contentType === 'application/pdf' && (
            <Button aria-label={`Trích chỉ số từ ${f.fileName}`} disabled={extracting} onClick={() => onExtract(f)}>
              Trích chỉ số
            </Button>
          )}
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
