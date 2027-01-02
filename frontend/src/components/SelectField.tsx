import * as Select from '@radix-ui/react-select';
import { useEffect, useId, useRef, useState } from 'react';
import { Icon } from './Icon';

/** Radix không nhận mục có giá trị rỗng, nên mục rỗng đi qua một giá trị thế chỗ. */
const EMPTY = '__empty__';

type Option = { value: string; label: string };

type Props = {
  label: string;
  options: readonly Option[];
  value?: string;
  defaultValue?: string;
  name?: string;
  required?: boolean;
  disabled?: boolean;
  /** Cùng hình với `onChange` của `<select>`: người gọi đọc `e.target.value`. */
  onChange?: (e: { target: { value: string } }) => void;
  /** `bare` là kiểu không viền, dùng trong khung chat. */
  variant?: 'field' | 'bare';
};

const TRIGGER = {
  field: 'rounded-control border-control bg-surface hover:border-primary min-h-11 w-full border px-3 text-base',
  bare: 'rounded-control text-primary hover:bg-canvas min-h-11 min-w-0 flex-1 px-2 font-semibold',
};

/** Giữ giá trị đang chọn cho cả kiểu điều khiển từ ngoài lẫn kiểu để form tự giữ. */
function useSelected({ value, defaultValue, options, onChange }: Props) {
  const initial = defaultValue ?? options[0]?.value ?? '';
  const [inner, setInner] = useState(initial);
  const trigger = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    const form = trigger.current?.closest('form');
    const reset = () => setInner(initial);
    form?.addEventListener('reset', reset);
    return () => form?.removeEventListener('reset', reset);
  }, [initial]);
  const choose = (next: string) => {
    const real = next === EMPTY ? '' : next;
    setInner(real);
    onChange?.({ target: { value: real } });
  };
  return { current: value ?? inner, choose, trigger };
}

function Item({ option }: { option: Option }) {
  return (
    <Select.Item
      value={option.value || EMPTY}
      className="rounded-control data-[highlighted]:bg-wash data-[state=checked]:text-primary flex min-h-10 cursor-pointer items-center gap-3 px-3 outline-none data-[state=checked]:font-semibold"
    >
      <span className="truncate">
        <Select.ItemText>{option.label}</Select.ItemText>
      </span>
      <Select.ItemIndicator className="text-primary ml-auto">
        <Icon name="check" />
      </Select.ItemIndicator>
    </Select.Item>
  );
}

function Menu({ options, into }: { options: readonly Option[]; into: HTMLElement | null }) {
  return (
    <Select.Portal container={into ?? undefined}>
      <Select.Content
        position="popper"
        sideOffset={4}
        className="rounded-panel border-line bg-surface shadow-panel z-50 max-h-(--radix-select-content-available-height) w-max max-w-[min(32rem,calc(100vw-2rem))] min-w-(--radix-select-trigger-width) overflow-hidden border"
      >
        <Select.Viewport className="p-1">
          {options.map((o) => (
            <Item key={o.value} option={o} />
          ))}
        </Select.Viewport>
      </Select.Content>
    </Select.Portal>
  );
}

export function SelectField(props: Props) {
  const { label, options, name, required, disabled, variant = 'field' } = props;
  const id = useId();
  const { current, choose, trigger } = useSelected(props);
  // Hộp thoại mở bằng showModal nằm lớp trên cùng, danh sách phải nằm trong đó mới thấy.
  const [dialog, setDialog] = useState<HTMLElement | null>(null);
  // Ô bắt buộc thì mục rỗng chỉ là chữ gợi ý, để trình duyệt còn chặn khi chưa chọn.
  const hint = required ? options.find((o) => o.value === '') : undefined;
  const shown = options.filter((o) => o !== hint);
  const hasEmpty = shown.some((o) => o.value === '');

  return (
    <div className={variant === 'bare' ? 'flex min-w-0 flex-1' : 'grid min-w-0 gap-1.5'}>
      <label htmlFor={id} className={variant === 'bare' ? 'sr-only' : 'text-sm font-semibold'}>
        {label}
      </label>
      <Select.Root
        value={current || (hasEmpty ? EMPTY : '')}
        onValueChange={choose}
        onOpenChange={(open) => open && setDialog(trigger.current?.closest('dialog') ?? null)}
        required={required}
        disabled={disabled}
      >
        <Select.Trigger
          ref={trigger}
          id={id}
          className={`${TRIGGER[variant]} group flex items-center justify-between gap-2 text-left disabled:opacity-60`}
        >
          <span className="truncate">
            <Select.Value placeholder={hint?.label ?? 'Chọn'} />
          </span>
          <Select.Icon className="text-muted shrink-0 transition-transform group-data-[state=open]:rotate-180">
            <Icon name="chevron" />
          </Select.Icon>
        </Select.Trigger>
        <Menu options={shown} into={dialog} />
      </Select.Root>
      {name && <input type="hidden" name={name} value={current} />}
    </div>
  );
}
