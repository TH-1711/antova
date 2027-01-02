import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Icon } from '@/components/Icon';
import { Thinking } from '@/components/Thinking';
import { Typewriter } from '@/components/Typewriter';
import { QUICK, type QuickKey } from '@/lib/quickAnswers';
import { useQuery } from '@/lib/useQuery';

const THINK_MS = 1200;

export function QuickChips({ onPick }: { onPick: (key: QuickKey) => void }) {
  return (
    <div className="@container">
      <ul className="grid gap-2 @xl:flex @xl:justify-center">
        {QUICK.map((q) => (
          <li key={q.key}>
            <button
              type="button"
              onClick={() => onPick(q.key)}
              className="border-line bg-surface text-muted hover:border-primary hover:text-primary inline-flex min-h-10 w-full items-center justify-center gap-2 rounded-full border px-4 font-medium"
            >
              <Icon name={q.icon} />
              {q.label}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Câu trả lời nhanh, tính thẳng từ dữ liệu đang có nên không cần chọn gói. */
export function QuickReply({ kind }: { kind: QuickKey }) {
  const quick = QUICK.find((q) => q.key === kind) ?? QUICK[0];
  const { data, error } = useQuery(`quick:${quick.key}`, quick.load);
  // Số liệu có sẵn thì tính xong ngay; vẫn cho kiến bò một nhịp để thấy TovaBot đang làm.
  const [ready, setReady] = useState(false);
  const [typed, setTyped] = useState(false);
  const done = useCallback(() => setTyped(true), []);
  useEffect(() => {
    const timer = setTimeout(() => setReady(true), THINK_MS);
    return () => clearTimeout(timer);
  }, []);
  return (
    <div aria-live="polite" className="grid gap-3">
      <p className="bg-navy text-surface rounded-panel ml-auto max-w-[90%] px-4 py-2">{quick.label}</p>
      {error && <Alert>{error}</Alert>}
      {!error && !(data && ready) && <Thinking text="TovaBot đang tổng hợp" />}
      {data && ready && (
        <div className="border-line bg-surface rounded-panel mr-auto grid max-w-[90%] gap-2 border px-4 py-3">
          <p>
            <Typewriter text={data.intro} onDone={done} />
          </p>
          <ul className="grid gap-2">
            {(typed ? data.links : []).map((link) => (
              <li key={link.to}>
                <Link to={link.to} className="text-primary font-semibold wrap-break-word hover:underline">
                  {link.text}
                </Link>
                <span className="text-muted block text-xs">{link.note}</span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
