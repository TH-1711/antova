import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { EmptyState } from '@/components/EmptyState';
import { SourceList } from '@/components/SourceList';
import { Tag } from '@/components/Tag';
import type { Question } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';

type Props = { questions: readonly Question[]; loaded: boolean; error: string };

/** Câu hỏi và câu trả lời của TovaBot, mới nhất ở trên. Lỗi tải do AskForm báo. */
export function QuestionList({ questions, loaded, error }: Props) {
  return (
    <>
      {!loaded && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải câu hỏi…
        </p>
      )}
      {loaded && questions.length === 0 && <EmptyState title="Chưa có câu hỏi nào cho gói này" />}
      <ol aria-live="polite" className="divide-line grid divide-y">
        {questions.map((question) => (
          <Answer key={question.id} question={question} />
        ))}
      </ol>
    </>
  );
}

function Answer({ question: q }: { question: Question }) {
  return (
    <li className="grid gap-3 py-4 first:pt-0 last:pb-0">
      <div className="min-w-0">
        <p className="font-semibold wrap-break-word whitespace-pre-wrap">{q.text}</p>
        <p className="text-muted text-sm">{formatDateTime(q.createdAt)}</p>
      </div>
      {q.status === 'PENDING' && <p className="text-muted">TovaBot đang trả lời…</p>}
      {q.status === 'FAILED' && (
        <Alert>{q.failureReason ?? 'TovaBot chưa trả lời được. Kiểm tra dịch vụ AI rồi hỏi lại.'}</Alert>
      )}
      {q.status === 'DONE' && (
        <>
          <AiModeTag mode={q.aiMode} />
          <p className="max-w-prose min-w-0 wrap-break-word whitespace-pre-wrap">{q.answer}</p>
          {q.citations.length > 0 ? (
            <SourceList sources={q.citations} />
          ) : (
            <div>
              <Tag tone="warning">Không tìm thấy căn cứ trong hồ sơ</Tag>
            </div>
          )}
        </>
      )}
    </li>
  );
}
