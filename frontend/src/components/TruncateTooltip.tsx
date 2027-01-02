import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';

type Tip = { text: string; x: number; y: number; above: boolean; host: Element };

const isCut = (el: Element) => el.scrollWidth > el.clientWidth + 1 && getComputedStyle(el).textOverflow === 'ellipsis';

/** Phần tử cần hiện chữ: có `data-tip`, hoặc đang bị cắt bằng "…" (nó, cha gần nó, hay con của nó). */
function ownerOf(target: Element): HTMLElement | null {
  const tipped = target.closest<HTMLElement>('[data-tip]');
  if (tipped) return tipped;
  for (let el: Element | null = target, depth = 0; el && depth < 3; el = el.parentElement, depth += 1) {
    if (el instanceof HTMLElement && isCut(el)) return el;
  }
  return target.matches('a, button') ? ([...target.querySelectorAll<HTMLElement>('*')].find(isCut) ?? null) : null;
}

function tipFor(target: EventTarget): Tip | null {
  const own = target instanceof Element ? ownerOf(target) : null;
  const text = own?.dataset.tip ?? own?.textContent;
  if (!own || !text) return null;
  const box = own.getBoundingClientRect();
  const above = box.top > 60;
  const x = Math.min(Math.max(box.left, 8), Math.max(8, window.innerWidth - 328));
  return { text, x, above, y: above ? box.top - 6 : box.bottom + 6, host: own.closest('dialog') ?? document.body };
}

/** Một tooltip dùng chung cho mọi chữ bị cắt bằng "…", khỏi gắn riêng từng chỗ. */
export function TruncateTooltip() {
  const [tip, setTip] = useState<Tip | null>(null);

  useEffect(() => {
    const show = (e: Event) => setTip(e.target ? tipFor(e.target) : null);
    const hide = () => setTip(null);
    const key = (e: KeyboardEvent) => e.key === 'Escape' && hide();
    const events = [
      ['pointerover', show],
      ['focusin', show],
      ['focusout', hide],
      ['pointerdown', hide],
      ['scroll', hide],
    ] as const;
    for (const [name, handler] of events) document.addEventListener(name, handler, true);
    document.addEventListener('keydown', key);
    return () => {
      for (const [name, handler] of events) document.removeEventListener(name, handler, true);
      document.removeEventListener('keydown', key);
    };
  }, []);

  if (!tip) return null;
  return createPortal(
    <div
      role="tooltip"
      // Toạ độ chỉ biết lúc chạy nên không viết thành class được.
      // eslint-disable-next-line no-restricted-syntax
      style={{ left: tip.x, top: tip.y }}
      className={`bg-ink text-surface rounded-control shadow-panel pointer-events-none fixed z-50 max-w-80 px-3 py-1.5 text-sm wrap-break-word ${tip.above ? '-translate-y-full' : ''}`}
    >
      {tip.text}
    </div>,
    tip.host,
  );
}
