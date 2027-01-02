import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DownloadButton } from '@/components/DownloadButton';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import type { Bid } from '@/lib/bids';
import { dossiersApi, formatSize, type BidFile } from '@/lib/dossiersApi';
import type { ApprovalData } from './useApprovalData';

export function AttachmentsPanel({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const { data: files, error } = data.files;

  return (
    <Panel title="File đính kèm">
      {error && <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>}
      {!files && !error && (
        <p role="status" className="text-muted">
          Đang tải file hồ sơ…
        </p>
      )}
      {files?.length === 0 && (
        <EmptyState
          title="Chưa có file đính kèm"
          description="Bộ hồ sơ sẽ chỉ gồm bản nháp, mục lục, và kết quả chấm nếu hồ sơ đã được chấm."
          action={
            !bid.dossierLocked && (
              <LinkButton to={`/tenders/${bid.tender.id}/dossier/upload`}>Tải hồ sơ lên</LinkButton>
            )
          }
        />
      )}
      {files && files.length > 0 && <AttachmentList bidId={bid.id} files={files} />}
    </Panel>
  );
}

function AttachmentList({ bidId, files }: { bidId: string; files: BidFile[] }) {
  return (
    <ul aria-label="File trong hồ sơ" className="grid gap-3">
      {files.map((file) => (
        <li key={file.id} className="border-line flex flex-wrap items-center gap-3 border-b pb-3 last:border-0">
          <div className="min-w-0 flex-1">
            <p className="font-semibold wrap-anywhere">{file.fileName}</p>
            <p className="text-muted tabular-nums">{formatSize(file.sizeBytes)}</p>
          </div>
          <DownloadButton fileName={file.fileName} label="Tải về" load={() => dossiersApi.content(bidId, file.id)} />
        </li>
      ))}
    </ul>
  );
}
