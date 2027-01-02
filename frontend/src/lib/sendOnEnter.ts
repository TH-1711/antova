import type { KeyboardEvent } from 'react';

/** Ô hỏi TovaBot: Enter gửi như các khung chat, Shift+Enter xuống dòng. */
export const sendOnEnter = (busy: boolean) => (e: KeyboardEvent<HTMLTextAreaElement>) => {
  // Đang gõ dở bằng bộ gõ thì để bộ gõ nhận Enter.
  if (e.key !== 'Enter' || e.shiftKey || e.nativeEvent.isComposing) return;
  e.preventDefault();
  if (!busy) e.currentTarget.form?.requestSubmit();
};
