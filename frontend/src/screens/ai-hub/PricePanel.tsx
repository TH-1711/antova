import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { departmentApi } from '@/lib/departments';
import { dossiersApi } from '@/lib/dossiersApi';
import { useSubmit } from '@/lib/useSubmit';
import { useQuery } from '@/lib/useQuery';

function Form({ bidId, onSaved }: { bidId: string; onSaved: () => void }) {
  const data = useQuery(`price:${bidId}`, (signal) =>
    Promise.all([departmentApi.members(signal), dossiersApi.priceViewers(bidId, signal)]),
  );
  const { pending, error, onSubmit } = useSubmit(async (form) => {
    await dossiersApi.choosePriceViewers(bidId, form.getAll('user').map(String));
    onSaved();
    data.reload();
  });
  if (data.error) return <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{data.error}</Alert>;
  if (!data.data) {
    return (
      <p role="status" className="text-muted">
        Đang tải danh sách…
      </p>
    );
  }
  const [members, viewers] = data.data;
  const others = members.filter((m) => m.role !== 'ADMIN');
  if (others.length === 0) return <p className="text-muted">Công ty chưa có thành viên nào khác.</p>;
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="grid justify-items-start gap-2">
      {others.map((m) => (
        <label key={m.id} className="flex min-h-11 items-center gap-2">
          <input type="checkbox" name="user" value={m.id} defaultChecked={viewers.includes(m.id)} />
          {m.fullName}
        </label>
      ))}
      {error && <Alert>{error}</Alert>}
      <Button type="submit" busy={pending}>
        Lưu người được xem giá
      </Button>
    </form>
  );
}

/** Bid Manager chọn ai được xem giá của gói. Bid Manager luôn xem được, AI không đọc bảng giá. */
export function PricePanel({ bidId, onSaved }: { bidId: string; onSaved: () => void }) {
  return (
    <div className="grid gap-2 py-3">
      <h3 className="font-semibold">Người được xem giá</h3>
      <p className="text-muted text-sm">Bid Manager luôn xem được. AI không đọc bảng giá.</p>
      <Form bidId={bidId} onSaved={onSaved} />
    </div>
  );
}
