import { useEffect, useId, useRef } from 'react';
import { DeclineForm } from '@/components/DeclineForm';

type Props = { tender: { id: string; name: string }; onSaved: () => void; onCancel: () => void };

/** Ô lý do NO GO cho danh sách: một dòng của bảng không đủ rộng để chứa form. */
export function DeclineDialog({ tender, onSaved, onCancel }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const title = useId();
  useEffect(() => {
    const dialog = ref.current;
    const opener = document.activeElement;
    dialog?.showModal();
    return () => {
      dialog?.close();
      if (opener instanceof HTMLElement) opener.focus();
    };
  }, []);
  return (
    <dialog
      ref={ref}
      aria-labelledby={title}
      onCancel={onCancel}
      className="rounded-panel border-line bg-surface text-ink backdrop:bg-ink/40 m-auto max-h-[calc(100dvh-1.5rem)] w-[min(32rem,calc(100%-1.5rem))] overflow-y-auto border p-4 text-left whitespace-normal sm:p-5"
    >
      <h2 id={title} className="mb-4 wrap-anywhere">
        NO GO: {tender.name}
      </h2>
      <DeclineForm tenderId={tender.id} onSaved={onSaved} onCancel={onCancel} />
    </dialog>
  );
}
