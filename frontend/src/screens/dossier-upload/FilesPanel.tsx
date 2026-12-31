import { useState } from 'react';
import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { FilePicker } from '@/components/FilePicker';
import { Icon } from '@/components/Icon';
import { IconBadge } from '@/components/IconBadge';
import { Panel } from '@/components/Panel';
import { countPages, type DossierFile } from '@/lib/dossierFiles';
import { useDossierFiles } from './useDossierFiles';

export function FilesPanel({ tenderId }: { tenderId: string }) {
  const { files, error, add, remove } = useDossierFiles();
  const [tried, setTried] = useState(false);
  const navigate = useNavigate();

  function grade() {
    if (files.length === 0) return setTried(true);
    // Chỉ chuyển tên file: máy chủ chưa nhận được nội dung.
    void navigate(`/tenders/${tenderId}/dossier`, { state: { files: files.map((f) => f.name) } });
  }

  return (
    <Panel title="Giấy tờ trong hồ sơ dự thầu" icon="upload">
      <div className="grid grid-cols-1 gap-4">
        <FilePicker
          multiple
          onPick={(picked) => {
            // Đã chọn file thì lời nhắc cũ hết hiệu lực, bỏ file sau đó không tự hiện lại.
            setTried(false);
            void add(picked);
          }}
        />
        {error && (
          <Alert>
            <span className="wrap-anywhere">{error}</span>
          </Alert>
        )}
        <FileList files={files} onRemove={remove} />
        {tried && files.length === 0 && <Alert>Chọn ít nhất một file trước khi chấm thử.</Alert>}
        <div>
          <Button variant="primary" onClick={grade}>
            Chấm thử hồ sơ ({files.length} file)
            <Icon name="next" />
          </Button>
        </div>
        <p className="text-muted flex gap-2">
          <Icon name="help" />
          Đây là bước kiểm trước, không phải nộp thầu. Bạn vẫn nộp E-HSDT trên Hệ thống mạng đấu thầu quốc gia. Bản này
          chưa đọc nội dung file.
        </p>
      </div>
    </Panel>
  );
}

function FileList({ files, onRemove }: { files: DossierFile[]; onRemove: (name: string) => void }) {
  return (
    <ul aria-label="File đã chọn" aria-live="polite" className="grid grid-cols-1 gap-3 empty:hidden">
      {files.map((file) => (
        <li key={file.name} className="border-line flex flex-wrap items-center gap-3 border-t pt-3">
          <IconBadge name="file" />
          <div className="min-w-0 flex-1 basis-32">
            <p className="text-base font-semibold wrap-anywhere">{file.name}</p>
            <p className="text-muted tabular-nums">{countPages(file.text)} trang</p>
          </div>
          <Button aria-label={`Bỏ ${file.name}`} onClick={() => onRemove(file.name)}>
            <Icon name="trash" />
            Bỏ
          </Button>
        </li>
      ))}
    </ul>
  );
}
