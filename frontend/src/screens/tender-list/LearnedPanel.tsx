import { Link } from 'react-router';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { preferenceApi, type PreferenceSignal } from '@/lib/preferences';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

function Learned({ item, onRemoved }: { item: PreferenceSignal; onRemoved: () => void }) {
  const { pending, error, run } = useAction();
  const remove = async () => {
    if (await run(() => preferenceApi.remove(item.id))) onRemoved();
  };
  return (
    <li className="border-line grid gap-2 border-b py-3 first:pt-0 last:border-0 last:pb-0">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="grid min-w-0 flex-1 basis-60 gap-1">
          <p className="font-semibold wrap-anywhere">{item.meaning}</p>
          <p className="text-muted text-sm wrap-anywhere">
            Từ câu “{item.quote}” khi bỏ gói{' '}
            <Link to={`/tenders/${item.tenderId}`} className="text-primary hover:underline">
              {item.tenderName}
            </Link>
          </p>
          <AiModeTag mode={item.aiMode} />
        </div>
        <Button aria-label={`Xóa: ${item.meaning}`} disabled={pending} onClick={() => void remove()}>
          Xóa
        </Button>
      </div>
      {error && <Alert>{error}</Alert>}
    </li>
  );
}

/** Những điều AI hiểu từ lý do NO GO. Có hiệu lực ngay, thấy sai thì xóa. onChanged để danh sách phía sau xếp lại. */
export function LearnedPanel({ onChanged }: { onChanged: () => void }) {
  const { data, error, reload } = useQuery('learned', preferenceApi.list);
  const removed = () => {
    reload();
    onChanged();
  };
  return (
    <section className="border-line mt-6 border-t pt-5">
      <h3 className="mb-3 font-semibold">Hiểu từ lý do bạn bỏ gói</h3>
      <div className="grid gap-4">
        <p className="text-muted max-w-prose">
          Gói giống các điều này bị xếp thấp hơn, không bị loại. Thấy sai thì xóa, thứ hạng trở lại như cũ.
        </p>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && <p role="status">Đang tải…</p>}
        {data && data.length === 0 && (
          <EmptyState
            title="Chưa hiểu thêm điều gì"
            description="Khi không tham gia một gói, hãy ghi lý do. Lần sau gói tương tự sẽ xếp thấp hơn."
          />
        )}
        {data && data.length > 0 && (
          <ul>
            {data.map((item) => (
              <Learned key={item.id} item={item} onRemoved={removed} />
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
