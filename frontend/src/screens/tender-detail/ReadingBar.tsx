import type { ExtractionStep } from '@/lib/api';
import './reading.css';

export type Progress = { step: ExtractionStep; percent: number };

const LABELS: Record<ExtractionStep, string> = {
  QUEUED: 'Đang chờ tới lượt…',
  READING: 'AI đang đọc HSMT…',
  SAVING: 'Đang lưu kết quả…',
  DONE: 'Đã đọc xong',
  FAILED: 'Chưa đọc được HSMT',
};

const STILL = 'bg-primary h-full rounded-full';
const FILLS: Record<ExtractionStep, string> = {
  QUEUED: `${STILL} w-0`,
  READING: `${STILL} w-2/5 motion-safe:animate-[reading-slide_1.4s_ease-in-out_infinite]`,
  SAVING: `${STILL} w-[90%]`,
  DONE: `${STILL} w-full`,
  FAILED: `${STILL} w-0`,
};

/** Lúc đang đọc không đo được tới đâu, nên thanh chạy qua lại. Máy tắt chuyển động thì thanh đứng yên. */
export function ReadingBar({ step, percent }: Progress) {
  return (
    <div className="grid gap-1">
      <p className="text-muted flex justify-between gap-3 text-sm">
        <span>{LABELS[step]}</span>
        <span className="tabular-nums">{percent}%</span>
      </p>
      <div
        role="progressbar"
        aria-label={LABELS[step]}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={percent}
        className="bg-line h-2 overflow-hidden rounded-full"
      >
        <div className={FILLS[step]} />
      </div>
    </div>
  );
}
