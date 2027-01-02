import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { CATEGORIES } from '@/lib/categories';
import { tasteApi, type TasteProfile } from '@/lib/matching';
import { PROVINCES } from '@/lib/provinces';
import { useSubmit } from '@/lib/useSubmit';
import { ChoiceGroup } from './ChoiceGroup';
import { PriceRange } from './PriceRange';
import { toProfile } from './toProfile';
import { useUnsavedWarning } from '@/lib/useUnsavedWarning';

export function TasteForm({ profile, onSaved }: { profile: TasteProfile; onSaved: () => void }) {
  const { markDirty, markSaved } = useUnsavedWarning('Khẩu vị chưa lưu sẽ mất. Vẫn thoát?');
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await tasteApi.save(toProfile(form));
    markSaved();
    onSaved();
  });

  return (
    <form className="grid gap-6" noValidate onSubmit={onSubmit} onChange={markDirty}>
      {error && <Alert>{error}</Alert>}
      <ChoiceGroup legend="Lĩnh vực" name="categories" options={CATEGORIES} selected={profile.categories} />
      <ChoiceGroup legend="Địa bàn" name="provinces" options={PROVINCES} selected={profile.provinces} />
      <PriceRange profile={profile} errors={fields} />
      <div>
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Lưu khẩu vị
        </Button>
      </div>
    </form>
  );
}
