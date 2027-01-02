import { Alert } from '@/components/Alert';
import { CategoryIcon } from '@/components/CategoryIcon';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Tag } from '@/components/Tag';
import { causeLabel } from '@/lib/lossReasons';
import { riskApi, type LossCase } from '@/lib/risks';
import { useAction } from '@/lib/useAction';
import { CaseTemplate } from './CaseTemplate';

type RowProps = { lossCase: LossCase; pending: boolean; onRemove: () => void };

/** Mỗi ca một dòng, bấm mở để xem lý do và bài học. */
function LossRow({ lossCase: c, pending, onRemove }: RowProps) {
  return (
    <li className="min-w-0">
      <details>
        <summary className="hover:bg-wash flex min-h-11 cursor-pointer items-center gap-3 px-2 py-2">
          <CategoryIcon category={c.category} />
          <span className="min-w-0 flex-1 font-semibold wrap-anywhere">{c.title}</span>
          <span className="text-muted text-sm">{c.category}</span>
        </summary>
        <div className="bg-canvas rounded-control m-2 grid gap-3 p-4 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_auto]">
          <div>
            <p className="text-danger text-sm font-semibold">Vì sao trượt</p>
            {c.cause && <p className="font-semibold">{causeLabel(c.cause)}</p>}
            <p className="wrap-anywhere whitespace-pre-wrap">{c.reason}</p>
            {c.requirement && (
              <p className="text-muted text-sm wrap-anywhere">
                Yêu cầu: {c.requirement.name}
                {c.requirement.page && `, trang ${c.requirement.page}`}
              </p>
            )}
            {c.source && (
              <p className="text-muted text-sm wrap-anywhere">
                {c.source.document}: “{c.source.quote}”
              </p>
            )}
          </div>
          <div>
            <p className="text-success text-sm font-semibold">Bài học</p>
            <p className="wrap-anywhere whitespace-pre-wrap">{c.lesson}</p>
          </div>
          <div className="self-center">
            {c.shared ? (
              <Tag>Dùng chung</Tag>
            ) : (
              <ConfirmButton
                label={`Xóa ${c.title}`}
                question={`Xóa “${c.title}”? Các cảnh báo đã có vẫn được giữ.`}
                busy={pending}
                onConfirm={onRemove}
              >
                Xóa
              </ConfirmButton>
            )}
          </div>
        </div>
        <div className="mx-2 mb-2">
          <CaseTemplate lossCase={c} />
        </div>
      </details>
    </li>
  );
}

export function LossCaseTable({ rows, onRemoved }: { rows: LossCase[]; onRemoved: () => void }) {
  const { pending, error, run } = useAction();

  async function remove(id: string) {
    if (await run(() => riskApi.removeLossCase(id))) onRemoved();
  }

  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <ul aria-label="Ca trượt thầu cũ" className="divide-line border-line grid divide-y border-t">
        {rows.map((c) => (
          <LossRow key={c.id} lossCase={c} pending={pending} onRemove={() => void remove(c.id)} />
        ))}
      </ul>
    </div>
  );
}
