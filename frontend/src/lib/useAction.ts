import { useState } from 'react';

/** Trạng thái của một thao tác bấm nút: đang gửi và lỗi. run trả true khi làm xong. */
export function useAction() {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState('');

  async function run(action: () => Promise<unknown>) {
    setPending(true);
    setError('');
    try {
      await action();
      return true;
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
      return false;
    } finally {
      setPending(false);
    }
  }

  return { pending, error, run };
}
