import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { ApiError } from '@/lib/api';
import { approvalsApi } from '@/lib/approvalsApi';
import { useSubmit } from '@/lib/useSubmit';

type Props = { bidId: string; lockId: string; onUnlocked: () => void; onFailed: () => void };

/** Nút Mở khóa, bấm thì hiện ô lý do ngay tại chỗ. */
export function UnlockForm(props: Props) {
  // null là chưa mở lần nào, để nút không tự giành focus lúc mới vào màn.
  const [asking, setAsking] = useState<boolean | null>(null);
  if (!asking) {
    return (
      <div>
        <Button autoFocus={asking === false} onClick={() => setAsking(true)}>
          Mở khóa
        </Button>
      </div>
    );
  }
  return <ReasonForm {...props} onCancel={() => setAsking(false)} />;
}

async function unlock({ bidId, lockId, onFailed }: Props, reason: string) {
  if (!reason) throw new ApiError('validation_error', 'Thông tin nhập chưa hợp lệ.', { reason: 'Ghi lý do mở khóa.' });
  try {
    await approvalsApi.unlock(bidId, lockId, reason);
  } catch (e) {
    onFailed();
    throw e;
  }
}

function ReasonForm(props: Props & { onCancel: () => void }) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await unlock(props, String(form.get('reason')).trim());
    props.onUnlocked();
  });

  return (
    <form aria-label="Mở khóa hồ sơ" onSubmit={onSubmit} className="grid max-w-prose gap-3">
      {/* Lỗi của riêng ô lý do thì hiện ngay dưới ô. */}
      {error && !fields.reason && <Alert>{error}</Alert>}
      <TextAreaField label="Lý do mở khóa" name="reason" maxLength={500} required autoFocus error={fields.reason} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" aria-disabled={pending} className="aria-disabled:opacity-60">
          Xác nhận mở khóa
        </Button>
        <Button onClick={props.onCancel}>Hủy</Button>
      </div>
    </form>
  );
}
