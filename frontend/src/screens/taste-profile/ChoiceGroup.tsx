type Props = {
  legend: string;
  name: string;
  options: readonly { value: string; label: string }[];
  selected: readonly string[];
};

/** Nhóm ô đánh dấu, chọn được nhiều. */
export function ChoiceGroup({ legend, name, options, selected }: Props) {
  return (
    <fieldset className="min-w-0">
      <legend className="mb-2 text-sm font-semibold">{legend}</legend>
      <div className="grid grid-cols-2 gap-x-3 sm:grid-cols-3 lg:grid-cols-4">
        {options.map((o) => (
          <label key={o.value} className="flex min-h-11 min-w-0 items-center gap-2">
            <input
              type="checkbox"
              name={name}
              value={o.value}
              defaultChecked={selected.includes(o.value)}
              className="accent-primary size-5 shrink-0"
            />
            <span className="min-w-0 wrap-break-word">{o.label}</span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
