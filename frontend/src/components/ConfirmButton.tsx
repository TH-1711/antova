import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';

type Props = {
  /** Chữ trên nút, là động từ: "Xóa". */
  children: ReactNode;
  /** Tên việc đầy đủ cho trình đọc màn hình: "Xóa Hợp đồng A". */
  label: string;
  /** Nói rõ sẽ mất gì. */
  question: string;
  busy: boolean;
  onConfirm: () => void;
  /** Khi children là icon thì nút đồng ý cần chữ riêng. */
  confirmText?: string;
  busyLabel?: string;
  /** Dáng của nút mở câu hỏi và nút đồng ý. */
  variant?: 'primary' | 'secondary' | 'danger' | 'interest';
  lift?: boolean;
  /** Việc làm mất dữ liệu thì nút đồng ý màu đỏ. Việc chỉ cần hỏi lại cho chắc thì đặt false. */
  danger?: boolean;
};

/** Nút cho việc không hoàn tác được: bấm lần đầu thì mở hộp hỏi lại. */
export function ConfirmButton(props: Props) {
  const { children, label, busy, variant, lift } = props;
  const [asking, setAsking] = useState(false);
  // Chạy xong, dù được hay lỗi, thì đóng hộp; lỗi hiện ở chỗ gọi.
  const [wasBusy, setWasBusy] = useState(busy);
  if (wasBusy !== busy) {
    setWasBusy(busy);
    if (!busy) setAsking(false);
  }

  return (
    <>
      <Button variant={variant} lift={lift} aria-label={label} onClick={() => setAsking(true)}>
        {children}
      </Button>
      {asking && <ConfirmDialog {...props} onCancel={() => setAsking(false)} />}
    </>
  );
}

/** Hộp thoại gốc của trình duyệt: giữ focus bên trong, Esc để đóng, đóng xong trả focus về nút đã mở. */
function useModal() {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    const opener = document.activeElement;
    dialog?.showModal();
    return () => {
      dialog?.close();
      if (opener instanceof HTMLElement) opener.focus();
    };
  }, []);
  return ref;
}

function ConfirmDialog(props: Props & { onCancel: () => void }) {
  const { label, question, busy, onConfirm, onCancel, danger = true, busyLabel = 'Đang xóa…' } = props;
  const title = useId();
  const text = useId();

  return (
    <dialog
      ref={useModal()}
      aria-labelledby={title}
      aria-describedby={text}
      onCancel={onCancel}
      className="rounded-panel border-line bg-surface text-ink backdrop:bg-ink/40 m-auto w-[min(28rem,calc(100%-1.5rem))] border p-5 text-left font-normal whitespace-normal"
    >
      <div className="flex gap-3">
        <span className={`shrink-0 ${danger ? 'text-danger' : 'text-warning'}`}>
          <Icon name="alert" />
        </span>
        <div className="grid min-w-0 gap-2">
          <h2 id={title} className="wrap-anywhere">
            {label}
          </h2>
          <p id={text} className="text-muted">
            {question}
          </p>
        </div>
      </div>
      <div className="mt-5 flex flex-wrap justify-end gap-2">
        <Button autoFocus onClick={onCancel}>
          {danger ? 'Giữ lại' : 'Hủy'}
        </Button>
        <Button variant={danger ? 'danger' : 'primary'} busy={busy} busyLabel={busyLabel} onClick={onConfirm}>
          {props.confirmText ?? props.children}
        </Button>
      </div>
    </dialog>
  );
}
