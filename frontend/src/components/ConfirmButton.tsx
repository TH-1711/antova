import { useState, type ReactNode } from 'react';
import { Button } from '@/components/Button';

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
  variant?: 'secondary' | 'danger' | 'interest';
  lift?: boolean;
};

/** Nút cho việc không hoàn tác được: bấm lần đầu thì hỏi lại ngay tại chỗ. */
export function ConfirmButton(props: Props) {
  const { children, label, question, busy, onConfirm, confirmText, busyLabel = 'Đang xóa…' } = props;
  const look = { variant: props.variant, lift: props.lift };
  const [asking, setAsking] = useState(false);
  if (!asking) {
    return (
      <Button {...look} aria-label={label} onClick={() => setAsking(true)}>
        {children}
      </Button>
    );
  }
  return (
    <div role="group" aria-label={label} className="grid max-w-64 gap-2 text-left whitespace-normal">
      <p className="text-sm">{question}</p>
      <div className="flex flex-wrap gap-2">
        <Button autoFocus onClick={() => setAsking(false)}>
          Giữ lại
        </Button>
        <Button {...look} busy={busy} busyLabel={busyLabel} onClick={onConfirm}>
          {confirmText ?? children}
        </Button>
      </div>
    </div>
  );
}
