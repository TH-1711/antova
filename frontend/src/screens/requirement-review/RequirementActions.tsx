import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { api, type Requirement } from '@/lib/api';
import { useAction } from '@/lib/useAction';
import { useMounted } from '@/lib/useMounted';

type Props = {
  id: string;
  confirmed: boolean;
  locked: boolean;
  /** Trượt cổng mà chưa sửa: server từ chối xác nhận, nên chỉ còn cách sửa. */
  mustEdit: boolean;
  titleId: string;
  onSelect: () => void;
  onEdit: () => void;
  onSaved: (next: Requirement) => void;
  onToggled: () => void;
  /** Chỉ có khi mọi yêu cầu đã xác nhận. */
  onShowSummary?: () => void;
};

/** Nút xác nhận hoặc bỏ xác nhận, và nút sửa. Mở form hay đổi yêu cầu thì khối này bị gỡ, nên lỗi cũ không còn. */
export function RequirementActions({ id, confirmed, locked, mustEdit, titleId, onSelect, onEdit, onSaved, onToggled, onShowSummary }: Props) {
  const { pending, error, run } = useAction();
  const mounted = useMounted();

  async function toggle() {
    onSelect();
    const body = confirmed ? { confirmed: false } : {};
    const done = await run(async () => onSaved(await api.reviewRequirement(id, body)));
    // Người dùng đã sang yêu cầu khác trong lúc chờ thì không kéo họ đi nữa.
    if (done && mounted.current) onToggled();
  }

  return (
    <div className="grid grid-cols-1 gap-3">
      {error && <Alert>{error}</Alert>}
      {onShowSummary && (
        <Button variant="primary" onClick={onShowSummary}>
          Xem tổng kết
        </Button>
      )}
      {!mustEdit && (
        <Button variant={confirmed ? 'secondary' : 'primary'} disabled={locked} busy={pending} busyLabel="Đang lưu…" aria-describedby={titleId} onClick={() => void toggle()}>
          {confirmed ? 'Bỏ xác nhận' : 'Xác nhận và sang yêu cầu sau'}
        </Button>
      )}
      <Button
        variant={mustEdit ? 'primary' : 'secondary'}
        disabled={locked || pending}
        aria-describedby={titleId}
        onClick={() => {
          onSelect();
          onEdit();
        }}
      >
        Sửa nội dung
      </Button>
    </div>
  );
}
