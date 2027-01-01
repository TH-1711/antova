type Props = { label: string; value: string; unit?: string; note?: string };

/** Số liệu chính của một screen, nền xanh nhạt. Mỗi screen nhiều nhất một thẻ. */
export function HeroCard({ label, value, unit, note }: Props) {
  return (
    <section
      aria-label={label}
      className="rounded-panel bg-wash grid min-w-0 content-center px-5 py-3"
    >
      <p className="text-sm">{label}</p>
      <p className="flex flex-wrap items-baseline gap-2">
        <span className="text-2xl font-semibold wrap-break-word tabular-nums">{value}</span>
        {unit && <span className="text-sm">{unit}</span>}
      </p>
      {note && <p className="text-sm">{note}</p>}
    </section>
  );
}
