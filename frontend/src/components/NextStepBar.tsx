import type { ReactNode } from 'react';
import type { NextStep } from '@/lib/nextStep';
import { LinkButton } from './LinkButton';

/** Một câu nói việc cần làm kế tiếp của gói, kèm nút đi thẳng tới chỗ làm. */
/** children là các lối tắt phụ, đứng trước nút việc tiếp theo. */
export function NextStepBar({ text, action, children }: NextStep & { children?: ReactNode }) {
  return (
    <div className="rounded-panel border-line bg-surface flex flex-wrap items-center justify-between gap-3 border p-3">
      <div className="min-w-0">
        <p className="text-muted text-xs">Việc tiếp theo</p>
        <p className="font-semibold wrap-break-word">{text}</p>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        {children}
        {action && (
          <LinkButton to={action.to} variant="primary">
            {action.label}
          </LinkButton>
        )}
      </div>
    </div>
  );
}
