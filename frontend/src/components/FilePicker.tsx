import { rejectReason } from '@/lib/textFile';
import { useId, useState } from 'react';
import { Alert } from './Alert';
import { IconBadge } from '@/components/IconBadge';

type Props = {
  onPick: (files: File[]) => void;
  /** Tên file đang chọn, chỉ dùng khi chọn một file. */
  picked?: string;
  multiple?: boolean;
};

/** Vùng chọn file viền đứt. Ô file trong suốt phủ cả vùng, nên bấm, kéo thả và bàn phím đều dùng được. */
export function FilePicker({ onPick, picked, multiple = false }: Props) {
  const id = useId();
  const [rejected, setRejected] = useState('');
  async function accept(files: File[]) {
    const reasons = await Promise.all(files.map(rejectReason));
    setRejected(reasons.filter(Boolean).join(' '));
    const good = files.filter((_, i) => !reasons[i]);
    if (good.length > 0) onPick(good);
  }
  return (
    <div className="grid grid-cols-1 gap-1.5">
      <div className="rounded-control border-control hover:border-primary hover:bg-wash has-focus-visible:outline-primary relative grid min-h-32 place-content-center justify-items-center gap-1 border-2 border-dashed p-4 text-center has-focus-visible:outline-3 has-focus-visible:outline-offset-2">
        {multiple && <IconBadge name="upload" />}
        <label htmlFor={id} className="text-primary text-base font-semibold">
          {multiple ? 'Chọn file hoặc kéo vào đây' : 'Chọn file chữ (.txt)'}
        </label>
        {multiple ? (
          <p id={`${id}-note`} className="text-muted">
            Chọn được nhiều file chữ (.txt). Chưa đọc được PDF.
          </p>
        ) : (
          <p className="text-muted text-sm wrap-anywhere" aria-live="polite">
            {picked || 'Bấm để chọn hoặc kéo file vào đây'}
          </p>
        )}
        <input
          id={id}
          type="file"
          accept=".txt,text/plain"
          multiple={multiple}
          aria-describedby={`${id}-note`}
          className="absolute inset-0 size-full cursor-pointer opacity-0"
          onChange={(e) => {
            const files = Array.from(e.target.files ?? []);
            // Xóa lựa chọn, để chọn lại đúng file vừa bỏ vẫn được.
            if (multiple) e.target.value = '';
            if (files.length > 0) void accept(files);
          }}
        />
      </div>
      {rejected && <Alert>{rejected}</Alert>}
      {!multiple && (
        <p id={`${id}-note`} className="text-muted text-sm">
          Chưa đọc được PDF. Xuất PDF ra .txt trước, ví dụ bằng pdftotext.
        </p>
      )}
    </div>
  );
}
