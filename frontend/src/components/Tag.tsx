import type { ReactNode } from 'react';

const TONES = {
  neutral: 'bg-canvas text-muted',
  info: 'bg-wash text-primary',
  success: 'bg-success/10 text-success',
  warning: 'bg-warning/10 text-warning',
  danger: 'bg-danger/10 text-danger',
};

/** Nhãn trạng thái. Luôn có chữ, không chỉ dùng màu. */
export function Tag({ tone = 'neutral', children }: { tone?: keyof typeof TONES; children: ReactNode }) {
  return (
    <span className={`inline-block rounded-md px-2 py-0.5 text-sm font-semibold ${TONES[tone]}`}>{children}</span>
  );
}
