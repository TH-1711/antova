import { useState } from 'react';
import { ApiError } from '@/lib/api';

/** Trạng thái chung của form: đang gửi, lỗi chung, lỗi từng ô. */
export function useSubmit(action: (form: FormData) => Promise<void>) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');
  const [fields, setFields] = useState<Record<string, string>>({});

  async function onSubmit(event: { preventDefault(): void; currentTarget: HTMLFormElement }) {
    event.preventDefault();
    if (pending) return;
    const form = new FormData(event.currentTarget);
    setPending(true);
    setError('');
    setFields({});
    try {
      await action(form);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
      if (e instanceof ApiError) setFields(e.fields);
    } finally {
      setPending(false);
    }
  }

  return { pending, error, fields, onSubmit };
}
