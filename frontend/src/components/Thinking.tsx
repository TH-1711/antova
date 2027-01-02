import tova from '@/assets/tova.webp';

const DOTS = ['', '[animation-delay:150ms]', '[animation-delay:300ms]'];

/** TovaBot đang nghĩ: kiến bò qua lại và ba chấm nhảy. Tắt chuyển động thì đứng yên, vẫn có chữ. */
export function Thinking({ text = 'TovaBot đang trả lời' }: { text?: string }) {
  return (
    <div role="status" className="grid gap-1">
      <span aria-hidden="true" className="block h-9 w-36">
        <span className="motion-safe:animate-crawl block w-9">
          <img src={tova} alt="" className="motion-safe:animate-waddle size-9 object-contain" />
        </span>
      </span>
      <span className="text-muted flex items-end gap-1">
        {text}
        <span aria-hidden="true" className="flex gap-0.5 pb-1">
          {DOTS.map((delay) => (
            <span key={delay} className={`bg-muted size-1.5 rounded-full motion-safe:animate-bounce ${delay}`} />
          ))}
        </span>
      </span>
    </div>
  );
}
