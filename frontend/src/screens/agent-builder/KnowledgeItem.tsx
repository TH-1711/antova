import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Tag } from '@/components/Tag';
import { knowledgeApi, type KnowledgeDocument } from '@/lib/consultations';
import { formatDate } from '@/lib/format';
import { useAction } from '@/lib/useAction';

const STATES = {
  DRAFT: { label: 'Chờ duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã duyệt', tone: 'success' },
  RETIRED: { label: 'Ngừng dùng', tone: 'neutral' },
} as const;

type Props = { document: KnowledgeDocument; onChanged: () => void };

export function KnowledgeItem({ document, onChanged }: Props) {
  const { pending, error, run } = useAction();
  const send = (call: () => Promise<unknown>) =>
    void run(async () => {
      await call();
      onChanged();
    });
  const state = STATES[document.status];

  return (
    <li className="grid min-w-0 gap-2 py-3 first:pt-0 last:pb-0">
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 font-semibold wrap-break-word">{`${document.title} (bản ${document.version})`}</p>
        <Tag tone={state.tone}>{state.label}</Tag>
        {document.expired && <Tag tone="danger">Hết hiệu lực</Tag>}
        {document.expiresOn && !document.expired && (
          <span className="text-muted text-sm">{`Hiệu lực đến ${formatDate(document.expiresOn)}`}</span>
        )}
      </div>
      <details>
        <summary className="text-primary min-h-10 cursor-pointer font-semibold">Xem nội dung</summary>
        <p className="whitespace-pre-wrap wrap-break-word">{document.content}</p>
      </details>
      {error && <Alert>{error}</Alert>}
      {document.canManage && document.status !== 'RETIRED' && (
        <div className="flex flex-wrap items-center gap-3">
          {document.status === 'DRAFT' && (
            <Button busy={pending} onClick={() => send(() => knowledgeApi.approve(document.id))}>
              Duyệt
            </Button>
          )}
          {document.status === 'APPROVED' && (
            <label className="flex min-h-10 items-center gap-2 font-semibold">
              <input
                type="checkbox"
                className="accent-navy size-4 shrink-0"
                checked={document.shared}
                disabled={pending}
                onChange={(e) => send(() => knowledgeApi.share(document.id, e.target.checked))}
              />
              Cho phép dùng khi tư vấn
            </label>
          )}
          <ConfirmButton
            label={`Ngừng dùng ${document.title}`}
            question="Tài liệu ngừng dùng thì không bật lại được."
            busy={pending}
            onConfirm={() => send(() => knowledgeApi.retire(document.id))}
          >
            Ngừng dùng
          </ConfirmButton>
        </div>
      )}
    </li>
  );
}
