import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { aiHubApi } from '@/lib/aiHub';
import { useRuns } from '@/lib/useRuns';
import { Answer } from './Answer';

export function Conversation({ bidId }: { bidId: string }) {
  const [text, setText] = useState('');
  const { runs, loaded, running, error, start } = useRuns(bidId, (signal) => aiHubApi.questions(bidId, signal));

  async function ask() {
    if (await start(() => aiHubApi.ask(bidId, text))) setText('');
  }

  return (
    <>
      <Panel title="Đặt câu hỏi">
        <form
          className="grid gap-3"
          onSubmit={(e) => {
            e.preventDefault();
            void ask();
          }}
        >
          {error && <Alert>{error}</Alert>}
          <TextAreaField
            label="Câu hỏi"
            required
            maxLength={1000}
            hint="Ví dụ: Bảo lãnh dự thầu cần hiệu lực bao nhiêu ngày?"
            value={text}
            onChange={(e) => setText(e.target.value)}
          />
          <div>
            <Button type="submit" variant="primary" busy={running} busyLabel="TovaBot đang trả lời…">
              Gửi câu hỏi
            </Button>
          </div>
        </form>
      </Panel>
      <Panel title="Câu hỏi gần đây">
        {!loaded && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải câu hỏi…
          </p>
        )}
        {loaded && runs.length === 0 && <EmptyState title="Chưa có câu hỏi nào cho gói này" />}
        <ol aria-live="polite" className="divide-line grid grid-cols-[minmax(0,1fr)] divide-y">
          {runs.map((question) => (
            <Answer key={question.id} question={question} />
          ))}
        </ol>
      </Panel>
    </>
  );
}
