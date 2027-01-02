import { useState } from 'react';

/** Một lựa chọn bật tắt của giao diện, nhớ qua lần tải trang. Trình duyệt chặn lưu thì chỉ giữ trong phiên. */
export function useStoredFlag(key: string) {
  const [on, setOn] = useState(() => {
    try {
      return localStorage.getItem(key) === '1';
    } catch {
      return false;
    }
  });
  const toggle = () => {
    setOn(!on);
    try {
      localStorage.setItem(key, on ? '0' : '1');
    } catch {
      /* không lưu được thì thôi */
    }
  };
  return [on, toggle] as const;
}
