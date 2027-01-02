import { useState } from 'react';
import { aiHubApi } from '@/lib/aiHub';
import { useRuns } from '@/lib/useRuns';

/** Hỏi đáp TovaBot của một lượt dự thầu. Đổi bidId thì dựng lại component bằng key, để không giữ chữ đang gõ. */
export function useQuestions(bidId: string) {
  const [text, setText] = useState('');
  const { runs, loaded, running, error, start, reload } = useRuns(bidId, (signal) => aiHubApi.questions(bidId, signal));

  // Câu đang gửi hiện ngay trên khung chat, không đợi máy chủ trả lời xong.
  const [sending, setSending] = useState('');
  async function onAsk() {
    const asked = text;
    setSending(asked);
    setText('');
    const started = await start(() => aiHubApi.ask(bidId, asked));
    if (!started) setText(asked);
    setSending('');
  }
  return { runs, loaded, running, error, reload, sending, text, onTextChange: setText, onAsk };
}
