import { useEffect, useRef } from 'react';
import { useBlocker } from 'react-router';

/** Hỏi lại khi rời trang mà còn thay đổi chưa lưu. Dùng ref để lưu xong chuyển trang được ngay. */
export function useUnsavedWarning(question: string) {
  const dirty = useRef(false);
  useBlocker(() => dirty.current && !window.confirm(question));

  useEffect(() => {
    const warn = (event: BeforeUnloadEvent) => {
      if (dirty.current) event.preventDefault();
    };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, []);

  return {
    markDirty: () => {
      dirty.current = true;
    },
    markSaved: () => {
      dirty.current = false;
    },
  };
}
