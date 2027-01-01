import { TextField } from '@/components/TextField';
import type { TasteProfile } from '@/lib/matching';

type Props = { profile: TasteProfile; errors: Record<string, string> };

export function PriceRange({ profile, errors }: Props) {
  return (
    <fieldset className="min-w-0">
      <legend className="mb-2 text-sm font-semibold">Khoảng giá gói thầu (đồng)</legend>
      <div className="grid items-start gap-3 sm:grid-cols-2">
        <TextField
          label="Giá thấp nhất"
          name="minPrice"
          inputMode="numeric"
          autoComplete="off"
          defaultValue={profile.minPrice?.toLocaleString('vi-VN') ?? ''}
          hint="Ví dụ 1.000.000.000"
          error={errors.minPrice}
        />
        <TextField
          label="Giá cao nhất"
          name="maxPrice"
          inputMode="numeric"
          autoComplete="off"
          defaultValue={profile.maxPrice?.toLocaleString('vi-VN') ?? ''}
          hint="Ví dụ 5.000.000.000"
          error={errors.maxPrice}
        />
      </div>
    </fieldset>
  );
}
