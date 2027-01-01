import { useState } from 'react';
import { aiHubApi } from '@/lib/aiHub';
import { useRuns } from '@/lib/useRuns';

/** Hỏi đáp TovaBot của một lượt dự thầu. Đổi bidId thì dựng lại component bằng key, để không giữ chữ đang gõ. */
export function useQuestions(bidId: string) {
  const [text, setText] = useState('');
  const { runs, loaded, running, error, start, reload } = useRuns(bidId, (signal) =>
    aiHubApi.questions(bidId, signal),
  );

  async function onAsk() {
    if (await start(() => aiHubApi.ask(bidId, text))) setText('');
  }

  return { runs, loaded, running, error, reload, text, onTextChange: setText, onAsk };
}
