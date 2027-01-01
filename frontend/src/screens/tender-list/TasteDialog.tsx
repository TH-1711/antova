import { useEffect, useRef, type SyntheticEvent } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { tasteApi } from '@/lib/matching';
import { useQuery } from '@/lib/useQuery';
import { LearnedPanel } from './LearnedPanel';
import { TasteForm } from './TasteForm';

type Props = { onClose: () => void; onSaved: () => void; onUnlearned: () => void };

/**
 * Trình duyệt có thể tự đóng dialog khi bấm Esc hai lần. Khi đó mở lại rồi đi qua onClose,
 * để còn hỏi về thay đổi chưa lưu.
 */
function useModal(onClose: () => void) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);

  const keepOpen = (event: SyntheticEvent<HTMLDialogElement>) => {
    if (event.currentTarget.open) return;
    event.currentTarget.showModal();
    onClose();
  };

  const cancel = (event: SyntheticEvent) => {
    event.preventDefault();
    onClose();
  };

  return { ref, onCancel: cancel, onClose: keepOpen };
}

function TasteContent({ onSaved }: { onSaved: () => void }) {
  const { data, error, reload } = useQuery('taste', tasteApi.get);
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return <p role="status">Đang tải khẩu vị…</p>;
  return <TasteForm profile={data} onSaved={onSaved} />;
}

export function TasteDialog({ onClose, onSaved, onUnlearned }: Props) {
  const modal = useModal(onClose);
  return (
    <dialog
      {...modal}
      aria-labelledby="taste-title"
      className="rounded-panel border-line bg-surface text-ink backdrop:bg-ink/40 m-auto max-h-[calc(100dvh-1.5rem)] w-[min(48rem,calc(100%-1.5rem))] overflow-y-auto border p-4 sm:p-5"
    >
      <div className="mb-4 flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 id="taste-title">Khẩu vị gói thầu</h2>
          <p className="text-muted mt-1">
            Danh sách gói thầu lọc và xếp theo các tiêu chí này. Bỏ trống nghĩa là không giới hạn.
          </p>
        </div>
        <Button className="min-h-11 min-w-11" aria-label="Đóng" onClick={onClose}>
          <Icon name="x" />
        </Button>
      </div>
      <TasteContent onSaved={onSaved} />
      <LearnedPanel onChanged={onUnlearned} />
    </dialog>
  );
}
