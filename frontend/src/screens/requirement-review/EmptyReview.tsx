import type { ReactNode } from 'react';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { failureOf, type Extraction } from '@/lib/api';

/** Chưa có yêu cầu để xét: AI đang đọc, lần trích bị lỗi, hoặc chưa trích gì. */
export function EmptyReview({ newest, action }: { newest?: Extraction; action: ReactNode }) {
  const failure = failureOf(newest);
  if (failure) return <Alert action={action}>{failure}</Alert>;
  const reading = newest?.status === 'PENDING';
  return (
    <Panel>
      <div role="status">
        <EmptyState
          title={reading ? 'AI đang đọc HSMT…' : 'Chưa có yêu cầu nào'}
          description={
            reading ? 'Yêu cầu sẽ tự hiện khi AI đọc xong.' : 'Trích yêu cầu ở trang chi tiết gói thầu rồi quay lại đây.'
          }
          action={action}
        />
      </div>
    </Panel>
  );
}
