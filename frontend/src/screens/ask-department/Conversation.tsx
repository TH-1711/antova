import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { consultationApi, knowledgeApi } from '@/lib/consultations';
import { useQuery } from '@/lib/useQuery';
import { useSubmit } from '@/lib/useSubmit';
import { AnswerCard } from './AnswerCard';

type Props = { departmentId: string; bidId: string | null };

/** Cho biết agent đang trả lời dựa vào đâu, trước khi người ta hỏi. */
function Sources({ departmentId }: { departmentId: string }) {
  const { data } = useQuery(`shared:${departmentId}`, (signal) => knowledgeApi.shared(departmentId, signal));
  if (!data) return null;
  return (
    <p className="text-muted">
      {data.length === 0
        ? 'Phòng này chưa chia sẻ tài liệu nào.'
        : `Tài liệu đang chia sẻ: ${data.map((d) => d.title).join(', ')}.`}
    </p>
  );
}

export function Conversation({ departmentId, bidId }: Props) {
  const history = useQuery(`consultations:${departmentId}`, (signal) => consultationApi.mine(departmentId, signal));
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await consultationApi.ask({ departmentId, bidId, question: String(form.get('question') ?? '') });
    history.reload();
  });

  return (
    <>
      <Panel>
        {/* Hỏi xong lịch sử dài thêm một dòng, key đổi theo để ô nhập trống lại. */}
        <form key={history.data?.[0]?.id ?? ''} onSubmit={(e) => void onSubmit(e)} className="grid gap-3">
          <Sources departmentId={departmentId} />
          <TextAreaField label="Câu hỏi" name="question" required maxLength={1000} error={fields.question} />
          {error && <Alert>{error}</Alert>}
          <div>
            <Button type="submit" variant="primary" busy={pending} busyLabel="Đang tìm căn cứ…">
              Hỏi
            </Button>
          </div>
        </form>
      </Panel>
      {history.error && <Alert action={<Button onClick={history.reload}>Tải lại</Button>}>{history.error}</Alert>}
      {!history.data && !history.error && (
        <p role="status" className="text-muted py-6 text-center">
          Đang tải câu đã hỏi…
        </p>
      )}
      {history.data?.length === 0 && <p className="text-muted">Bạn chưa hỏi phòng này câu nào.</p>}
      <ul aria-label="Câu đã hỏi" aria-live="polite" className="grid gap-3">
        {history.data?.map((item) => (
          <AnswerCard key={item.id} item={item} bidId={item.bidId} />
        ))}
      </ul>
    </>
  );
}
