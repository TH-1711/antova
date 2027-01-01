import { useId, useRef, useState } from 'react';
import { AiModeTag } from '@/components/AiModeTag';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import type { Requirement } from '@/lib/api';
import { OtherRequirements } from './OtherRequirements';
import { RequirementActions } from './RequirementActions';
import { RequirementDetails } from './RequirementDetails';
import { RequirementForm } from './RequirementForm';
import type { Selection } from './useSelection';

type Props = {
  requirements: Requirement[];
  selected: Requirement;
  selection: Selection;
  redoing: boolean;
  aiMode: 'MOCK' | 'API' | null;
  onSaved: (next: Requirement) => void;
};

/** Khung xét đúng một yêu cầu. Bấm "Sửa nội dung" thì cả khung thành form. */
export function ReviewPane({ requirements, selected, selection, redoing, aiMode, onSaved }: Props) {
  const [editingId, setEditingId] = useState('');
  // Chuyển sang yêu cầu khác là bỏ form đang mở, để chữ của yêu cầu này không lẫn sang yêu cầu kia.
  if (editingId && editingId !== selected.id) setEditingId('');
  const editing = editingId === selected.id;
  const pane = useRef<HTMLElement>(null);
  const titleId = useId();
  // Nút vừa bấm bị khóa hoặc bị gỡ nên mất focus, đưa về khung xét.
  const focusPane = () => pane.current?.focus();
  const close = () => {
    setEditingId('');
    focusPane();
  };

  return (
    <section ref={pane} tabIndex={-1} aria-labelledby={titleId} className="rounded-panel border-line bg-surface grid min-w-0 grid-cols-1 gap-3 border p-4 xl:p-5">
      {!editing && <PaneNav requirements={requirements} selected={selected} onSelect={selection.select} />}
      <AiModeTag mode={aiMode} />
      <p role="status" className="text-warning font-semibold empty:hidden">
        {redoing && 'Đang trích lại, xác nhận trên bản này sẽ mất khi bản mới xong.'}
      </p>
      {editing ? (
        <>
          <h2 id={titleId}>Đang sửa</h2>
          <RequirementForm
            key={selected.id}
            requirement={selected}
            onClose={close}
            onSaved={onSaved}
          />
        </>
      ) : (
        <>
          <RequirementDetails requirement={selected} titleId={titleId} />
          <RequirementActions
            key={selected.id}
            id={selected.id}
            confirmed={selected.confirmed}
            locked={redoing}
            mustEdit={!selected.guardPassed && !conditionRewritten(selected)}
            titleId={titleId}
            onSaved={onSaved}
            onSelect={() => selection.select(selected.id)}
            onEdit={() => setEditingId(selected.id)}
            onToggled={() => {
              if (!selected.confirmed) selection.advance();
              focusPane();
            }}
            onShowSummary={selection.allConfirmed ? selection.showSummary : undefined}
          />
          <OtherRequirements requirements={requirements} selectedId={selected.id} onPick={focusPane} />
        </>
      )}
    </section>
  );
}

/** Cùng quy tắc với backend: chỉ điều kiện đã khác bản AI trích mới tính là sửa câu trượt cổng. */
function conditionRewritten({ edited, condition, originalCondition }: Requirement) {
  return edited && originalCondition?.trim() !== condition.trim();
}

type NavProps ={ requirements: Requirement[]; selected: Requirement; onSelect: (id: string) => void };

/** Vị trí i/N và hai nút lùi, tới. Đi hết danh sách thì quay vòng. */
function PaneNav({ requirements, selected, onSelect }: NavProps) {
  const at = requirements.findIndex((r) => r.id === selected.id);
  const go = (step: number) => {
    const next = requirements[(at + step + requirements.length) % requirements.length];
    if (next) onSelect(next.id);
  };
  return (
    <div className="flex items-center justify-between gap-2">
      <p className="text-muted tabular-nums">
        Yêu cầu {at + 1} / {requirements.length}
      </p>
      <div className="flex gap-2">
        <Button aria-label="Yêu cầu trước" onClick={() => go(-1)}>
          <Icon name="back" />
        </Button>
        <Button aria-label="Yêu cầu sau" onClick={() => go(1)}>
          <Icon name="next" />
        </Button>
      </div>
    </div>
  );
}
