import { useEffect, useRef } from 'react';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { aiHubApi } from '@/lib/aiHub';
import { useQuery } from '@/lib/useQuery';
import { splitByQuote } from './splitByQuote';

type Props = { tenderId: string; page: number; quote: string };

/** Trang HSMT gốc dạng chữ trên một tờ giấy, tô câu trích của yêu cầu đang chọn. */
export function SourcePage({ tenderId, page, quote }: Props) {
  const { data, error, loading, reload } = useQuery(`${tenderId}/${page}`, (signal) =>
    aiHubApi.documentPage(tenderId, page, signal),
  );

  return (
    <section className="rounded-panel border-line bg-surface shadow-ink/10 grid min-w-0 grid-cols-1 gap-3 border p-4 shadow-lg sm:p-6 lg:sticky lg:top-4">
      <h2 className="sr-only">Trang gốc: trang {page}</h2>
      {loading && (
        // Cao bằng khung chữ, để đổi trang không đẩy khung xét phía dưới lên xuống trên điện thoại.
        <p role="status" className="text-muted h-[60dvh]">
          Đang tải trang {page}…
        </p>
      )}
      {!loading && error && (
        <Alert
          action={
            <div className="flex flex-wrap gap-3">
              <Button onClick={reload}>Tải lại</Button>
              <BackLink to={`/tenders/${tenderId}`}>Về trang chi tiết gói thầu</BackLink>
            </div>
          }
        >
          {error}
        </Alert>
      )}
      {!loading && data && <PageText text={data.text} quote={quote} />}
      <p aria-hidden="true" className="border-line text-muted border-t pt-3 text-center text-sm">
        Trang {page}
      </p>
    </section>
  );
}

function PageText({ text, quote }: { text: string; quote: string }) {
  const { before, match, after } = splitByQuote(text, quote);
  const frame = useRef<HTMLDivElement>(null);
  const mark = useRef<HTMLElement>(null);

  // Câu trích có thể nằm cuối trang dài, nên cuộn tới nó. Chỉ cuộn khung này: scrollIntoView cuộn cả trang.
  useEffect(() => {
    const box = frame.current;
    if (!box || !mark.current) return;
    const offset = mark.current.getBoundingClientRect().top - box.getBoundingClientRect().top;
    box.scrollTop += offset - box.clientHeight / 3;
  }, [text, quote]);

  return (
    <div className="grid grid-cols-1 gap-3">
      <p role="status" className="text-warning font-semibold empty:hidden">
        {!match && 'Không tìm thấy câu trích trong trang này'}
      </p>
      <div
        ref={frame}
        role="region"
        aria-label="Nội dung trang gốc"
        tabIndex={0}
        className="h-[60dvh] overflow-y-auto text-lg leading-loose wrap-break-word whitespace-pre-wrap"
      >
        {before}
        {match && (
          <mark ref={mark} className="bg-warning/20 text-ink rounded-sm">
            {match}
          </mark>
        )}
        {after}
      </div>
    </div>
  );
}
