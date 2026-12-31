import { useState } from 'react';
import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { EmptyState } from '@/components/EmptyState';
import { FilePicker } from '@/components/FilePicker';
import { Icon } from '@/components/Icon';
import { IconBadge } from '@/components/IconBadge';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { bidApi, type Bid } from '@/lib/bids';
import { formatSize, type BidFile } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';
import { useDossierFiles } from './useDossierFiles';

export function FilesPanel({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(tenderId, (signal) => bidApi.ofTender(tenderId, signal));
  return (
    <Panel title="Giấy tờ trong hồ sơ dự thầu" icon="upload">
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <Loading />}
      {data?.length === 0 && (
        <EmptyState
          title="Gói này chưa có trong Quản lý dự thầu"
          description="Thêm gói vào dự thầu rồi quay lại đây tải file."
          action={<LinkButton to={`/tenders/${tenderId}`}>Về trang chi tiết gói thầu</LinkButton>}
        />
      )}
      {data && data.length > 0 && <BidFiles bid={data[0]} tenderId={tenderId} />}
    </Panel>
  );
}

function Loading() {
  return (
    <p role="status" className="text-muted">
      Đang tải file hồ sơ…
    </p>
  );
}

function BidFiles({ bid, tenderId }: { bid: Bid; tenderId: string }) {
  const state = useDossierFiles(bid.id);
  const { files, error, uploading, add } = state;
  const [tried, setTried] = useState(false);
  const navigate = useNavigate();
  const count = files?.length ?? 0;

  function grade() {
    if (count === 0) return setTried(true);
    void navigate(`/tenders/${tenderId}/dossier`);
  }

  return (
    <div className="grid grid-cols-1 gap-4">
      {bid.dossierLocked ? (
        <p className="text-warning font-semibold">Hồ sơ đã khóa vì gói đã nộp, không thêm hay xóa file được.</p>
      ) : (
        <FilePicker
          multiple
          onPick={(picked) => {
            // Đã chọn file thì lời nhắc cũ hết hiệu lực, xóa file sau đó không tự hiện lại.
            setTried(false);
            void add(picked);
          }}
        />
      )}
      <p role="status" className="text-muted empty:hidden">
        {uploading && 'Đang tải file lên…'}
      </p>
      {error && (
        <Alert>
          <span className="wrap-anywhere">{error}</span>
        </Alert>
      )}
      <StoredFiles state={state} locked={bid.dossierLocked} uploading={uploading} />
      {tried && count === 0 && <Alert>Tải lên ít nhất một file trước khi chấm thử.</Alert>}
      <div>
        <Button variant="primary" onClick={grade}>
          Chấm thử hồ sơ ({count} file)
          <Icon name="next" />
        </Button>
      </div>
      <p className="text-muted flex gap-2">
        <Icon name="help" />
        Đây là bước kiểm trước, không phải nộp thầu. Bạn vẫn nộp E-HSDT trên Hệ thống mạng đấu thầu quốc gia. Bản này
        chưa đọc nội dung file.
      </p>
    </div>
  );
}

type StoredProps = { state: ReturnType<typeof useDossierFiles>; locked: boolean; uploading: boolean };

/** Danh sách file trên máy chủ, cùng trạng thái đang tải và lỗi tải. */
function StoredFiles({ state: { files, loadError, reload, removing, remove }, locked, uploading }: StoredProps) {
  if (loadError) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{loadError}</Alert>;
  if (!files) return <Loading />;
  return <FileList files={files} locked={locked} busy={removing || uploading} onRemove={remove} />;
}

type ListProps = { files: BidFile[]; locked: boolean; busy: boolean; onRemove: (id: string) => void };

function FileList({ files, locked, busy, onRemove }: ListProps) {
  return (
    <ul aria-label="File trong hồ sơ" aria-live="polite" className="grid grid-cols-1 gap-3 empty:hidden">
      {files.map((file) => (
        <li key={file.id} className="border-line flex flex-wrap items-center gap-3 border-b pb-3">
          <IconBadge name="file" />
          <div className="min-w-0 flex-1">
            <p className="text-base font-semibold wrap-anywhere">{file.fileName}</p>
            <p className="text-muted tabular-nums">{formatSize(file.sizeBytes)}</p>
          </div>
          {!locked && (
            <ConfirmButton
              label={`Xóa ${file.fileName}`}
              question="Xóa file này khỏi hồ sơ? Nội dung đã tải lên sẽ mất hẳn."
              busy={busy}
              onConfirm={() => onRemove(file.id)}
            >
              <Icon name="trash" />
              Xóa
            </ConfirmButton>
          )}
        </li>
      ))}
    </ul>
  );
}
