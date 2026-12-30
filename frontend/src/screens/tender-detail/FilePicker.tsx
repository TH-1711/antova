import { useId } from 'react';

type Props = { picked: string; onPick: (file: File) => void };

/** Vùng chọn file viền đứt. Ô file trong suốt phủ cả vùng, nên bấm, kéo thả và bàn phím đều dùng được. */
export function FilePicker({ picked, onPick }: Props) {
  const id = useId();
  return (
    <div className="grid grid-cols-1 gap-1.5">
      <div className="rounded-control border-control hover:border-primary hover:bg-wash has-focus-visible:outline-primary relative grid min-h-32 place-content-center gap-1 border-2 border-dashed p-4 text-center has-focus-visible:outline-3 has-focus-visible:outline-offset-2">
        <label htmlFor={id} className="text-primary font-semibold">
          Chọn file chữ (.txt)
        </label>
        <p className="text-muted text-sm wrap-anywhere" aria-live="polite">
          {picked || 'Bấm để chọn hoặc kéo file vào đây'}
        </p>
        <input
          id={id}
          type="file"
          accept=".txt,text/plain"
          aria-describedby={`${id}-note`}
          className="absolute inset-0 size-full cursor-pointer opacity-0"
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) onPick(file);
          }}
        />
      </div>
      <p id={`${id}-note`} className="text-muted text-sm">
        Chưa đọc được PDF. Xuất PDF ra .txt trước, ví dụ bằng pdftotext.
      </p>
    </div>
  );
}
