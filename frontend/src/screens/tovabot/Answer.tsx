import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { SourceList } from '@/components/SourceList';
import { Tag } from '@/components/Tag';
import type { Question } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';

export function Answer({ question: q }: { question: Question }) {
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
