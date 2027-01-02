import { useEffect, useRef, useState } from 'react';

const STEP_MS = 18;
const STEPS = 160;

const still = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

/** Hiện chữ dần như đang gõ. Câu dài thì gõ nhanh hơn để không phải đợi quá vài giây. */
export function Typewriter({ text, onDone }: { text: string; onDone: () => void }) {
  const [shown, setShown] = useState(() => (still() ? text.length : 0));
  const end = useRef<HTMLSpanElement>(null);

  useEffect(() => {
    if (shown >= text.length) {
      onDone();
      return;
    }
    const size = Math.max(1, Math.ceil(text.length / STEPS));
    const timer = setTimeout(() => {
      setShown((n) => n + size);
      end.current?.scrollIntoView({ block: 'nearest' });
    }, STEP_MS);
    return () => clearTimeout(timer);
  }, [shown, text, onDone]);

  return (
    <>
      {text.slice(0, shown)}
      <span ref={end} aria-hidden="true" className="text-primary motion-safe:animate-pulse">
        {shown < text.length ? '▍' : ''}
      </span>
    </>
  );
}
