import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LoadingCard } from '@/components/LoadingCard';
import { CheckPanel } from './CheckPanel';
import { TodoPanel } from './TodoPanel';
import type { useScore } from './useScore';

type Props = {
  tenderId: string;
  scoring: Pick<ReturnType<typeof useScore>, 'grade' | 'error'>;
  onReload: () => void;
  aiMode: 'MOCK' | 'API' | null;
  redoing: boolean;
};

/** Việc cần làm và bảng phép kiểm. Đang chấm hoặc chấm lỗi thì chưa hiện. */
export function GradeResults({ tenderId, scoring: { grade, error }, onReload, aiMode, redoing }: Props) {
  if (error) return <Alert action={<Button onClick={onReload}>Tải lại</Button>}>{error}</Alert>;
  if (!grade) return <LoadingCard>Đang chấm hồ sơ…</LoadingCard>;
  return (
    <>
      <TodoPanel tenderId={tenderId} rows={grade.rows} />
      <CheckPanel tenderId={tenderId} rows={grade.rows} aiMode={aiMode} redoing={redoing} />
    </>
  );
}
