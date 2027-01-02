import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import { CATEGORIES } from '@/lib/categories';
import type { MatchQuery } from '@/lib/matching';

const OPTIONS = [{ value: '', label: 'Tất cả lĩnh vực' }, ...CATEGORIES];

type Props = {
  filters: MatchQuery;
  onChange: (next: Partial<MatchQuery>) => void;
  /** Đường dẫn mở hộp khẩu vị, bộ lọc đã lưu của công ty. */
  tasteTo: string;
};

export function TenderFilters({ filters: { q, category }, onChange, tasteTo }: Props) {
  return (
    <form
      key={q}
      role="search"
      className="mb-4 grid items-end gap-3 sm:grid-cols-[1fr_14rem_auto_auto]"
      onSubmit={(e) => {
        e.preventDefault();
        onChange({ q: String(new FormData(e.currentTarget).get('q')).trim() });
      }}
    >
      <TextField
        label="Tìm gói thầu"
        name="q"
        type="search"
        defaultValue={q}
        maxLength={200}
        placeholder="Mã, tên gói, chủ đầu tư"
      />
      <SelectField
        label="Lĩnh vực"
        options={OPTIONS}
        value={category}
        onChange={(e) => onChange({ category: e.target.value })}
      />
      <Button type="submit">Tìm</Button>
      <LinkButton to={tasteTo}>
        <Icon name="sliders" />
        Khẩu vị
      </LinkButton>
    </form>
  );
}
