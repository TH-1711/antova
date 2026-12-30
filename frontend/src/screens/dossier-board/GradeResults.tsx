import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { CheckPanel } from './CheckPanel';
import { TodoPanel } from './TodoPanel';
import type { useScore } from './useScore';

type Props = {
  tenderId: string;
  scoring: ReturnType<typeof useScore>;
  aiMode: 'MOCK' | 'API' | null;
  redoing: boolean;
};

/** Việc cần làm và bảng phép kiểm. Đang chấm hoặc chấm lỗi thì chưa hiện. */
export function GradeResults({ tenderId, scoring: { grade, error, reload }, aiMode, redoing }: Props) {
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!grade) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang chấm hồ sơ…
      </p>
    );
  }
  return (
    <>
      <TodoPanel tenderId={tenderId} rows={grade.rows} />
      <CheckPanel tenderId={tenderId} rows={grade.rows} sample={grade.sample} aiMode={aiMode} redoing={redoing} />
    </>
  );
}
