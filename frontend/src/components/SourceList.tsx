type Props = { sources: readonly { page: number; quote: string }[] };

/** Căn cứ của kết quả AI: số trang và câu trích trong HSMT. */
export function SourceList({ sources }: Props) {
  if (sources.length === 0) return null;
  return (
    <div className="grid gap-1 text-sm">
      <p className="font-semibold">Căn cứ trong HSMT</p>
      <ul className="grid gap-1">
        {sources.map((s) => (
          <li key={`${s.page}|${s.quote}`} className="text-muted min-w-0 wrap-break-word">
            Trang {s.page}: “{s.quote}”
          </li>
        ))}
      </ul>
    </div>
  );
}
