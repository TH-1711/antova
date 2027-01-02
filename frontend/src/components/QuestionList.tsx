import { useCallback, useEffect, useRef, useState } from 'react';
import type { Question } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';
import { AiModeTag } from './AiModeTag';
import { Alert } from './Alert';
import { EmptyState } from './EmptyState';
import { SourceList } from './SourceList';
import { Tag } from './Tag';
import { Thinking } from './Thinking';
import { Typewriter } from './Typewriter';

type Props = {
  questions: readonly Question[];
  loaded: boolean;
  error: string;
  /** Câu vừa bấm gửi, máy chủ chưa nhận xong. */
  sending?: string;
  /** Kiểu khung chat: cũ ở trên, mới ở dưới, tự cuộn tới cuối. */
  chat?: boolean;
};

/** Những câu đã thấy đang chờ; khi trả lời xong thì gõ dần, còn lịch sử cũ hiện luôn. */
function useAwaited(questions: readonly Question[]) {
  const [awaited, setAwaited] = useState<ReadonlySet<string>>(new Set());
  const fresh = questions.filter((q) => q.status === 'PENDING' && !awaited.has(q.id));
  if (fresh.length > 0) setAwaited(new Set([...awaited, ...fresh.map((q) => q.id)]));
  return awaited;
}

function Asked({ text, at }: { text: string; at?: string }) {
  return (
    <div className="ml-auto grid max-w-[90%] justify-items-end gap-1">
      <p className="bg-navy text-surface rounded-panel min-w-0 px-4 py-2 wrap-break-word whitespace-pre-wrap">{text}</p>
      {at && <p className="text-muted text-xs">{formatDateTime(at)}</p>}
    </div>
  );
}

export function QuestionList({ questions, loaded, error, sending, chat }: Props) {
  const awaited = useAwaited(questions);
  const end = useRef<HTMLLIElement>(null);
  const ordered = chat ? [...questions].reverse() : questions;
  // Lúc máy chủ đã nhận, câu đó nằm trong danh sách rồi nên không vẽ lần nữa.
  const waiting = sending && !questions.some((q) => q.status === 'PENDING') ? sending : '';

  useEffect(() => {
    if (chat) end.current?.scrollIntoView({ block: 'nearest' });
  }, [chat, waiting, questions]);

  const pendingRow = waiting && (
    <li className="grid gap-3 py-4 first:pt-0 last:pb-0">
      <Asked text={waiting} />
      <Thinking />
    </li>
  );

  return (
    <>
      {!loaded && !error && <Thinking text="Đang tải câu hỏi" />}
      {!chat && loaded && questions.length === 0 && !waiting && <EmptyState title="Chưa có câu hỏi nào cho gói này" />}
      <ol aria-live="polite" className="grid grid-cols-[minmax(0,1fr)]">
        {!chat && pendingRow}
        {ordered.map((question) => (
          <Answer key={question.id} question={question} typed={awaited.has(question.id)} />
        ))}
        {chat && pendingRow}
        <li ref={end} aria-hidden="true" className="scroll-mb-52" />
      </ol>
    </>
  );
}

function Reply({ question: q, typed }: { question: Question; typed: boolean }) {
  const [done, setDone] = useState(!typed);
  const finish = useCallback(() => setDone(true), []);
  const answer = q.answer ?? '';
  return (
    <div className="border-line bg-surface rounded-panel grid max-w-[90%] justify-items-start gap-2 border px-4 py-3">
      <AiModeTag mode={q.aiMode} />
      <p className="max-w-prose min-w-0 wrap-break-word whitespace-pre-wrap">
        {typed ? <Typewriter text={answer} onDone={finish} /> : answer}
      </p>
      {done &&
        (q.citations.length > 0 ? (
          <SourceList sources={q.citations} />
        ) : (
          <Tag tone="warning">Không tìm thấy căn cứ trong hồ sơ</Tag>
        ))}
    </div>
  );
}

function Answer({ question: q, typed }: { question: Question; typed: boolean }) {
  return (
    <li className="grid grid-cols-[minmax(0,1fr)] gap-3 py-4 first:pt-0">
      <Asked text={q.text} at={q.createdAt} />
      {q.status === 'PENDING' && <Thinking />}
      {q.status === 'FAILED' && (
        <Alert>{q.failureReason ?? 'TovaBot chưa trả lời được. Kiểm tra dịch vụ AI rồi hỏi lại.'}</Alert>
      )}
      {q.status === 'DONE' && <Reply question={q} typed={typed} />}
    </li>
  );
}
