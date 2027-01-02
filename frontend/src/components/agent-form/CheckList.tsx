import type { Option } from '@/lib/agentHub';

type Props = { legend: string; options: Option[]; selected: string[]; onToggle: (value: string) => void };

export function CheckList({ legend, options, selected, onToggle }: Props) {
  return (
    <fieldset className="grid">
      <legend className="mb-1 text-sm font-semibold">{legend}</legend>
      {options.map((o) => (
        <label key={o.value} className="flex min-h-10 items-center gap-2">
          <input
            type="checkbox"
            className="accent-navy size-4 shrink-0"
            checked={selected.includes(o.value)}
            onChange={() => onToggle(o.value)}
          />
          <span className="min-w-0 wrap-break-word">{o.label}</span>
        </label>
      ))}
    </fieldset>
  );
}
