import { useEffect, useRef } from 'react';

/** false sau khi khối bị gỡ, để việc chạy xong muộn không đụng vào chỗ người dùng đang làm. */
export function useMounted() {
  const mounted = useRef(true);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);
  return mounted;
}
