import './reading.css';

/** Không biết AI đọc tới đâu nên không ghi phần trăm. Máy tắt chuyển động thì thanh đứng yên. */
export function ReadingBar() {
  return (
    <div role="progressbar" aria-label="AI đang đọc HSMT" className="bg-line h-2 overflow-hidden rounded-full">
      <div className="bg-primary h-full w-2/5 rounded-full motion-safe:animate-[reading-slide_1.4s_ease-in-out_infinite]" />
    </div>
  );
}
