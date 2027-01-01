import { HeroCard } from '@/components/HeroCard';
import { capabilityApi, factApi, type Capability } from '@/lib/capabilities';
import { useQuery } from '@/lib/useQuery';
import { ExpiryBoard } from './ExpiryPanel';
import { KINDS } from './kinds';

/** Dải gọn: có bao nhiêu mục trong kho, giấy nào sắp hết hạn. */
function SummaryBlock({ groups }: { groups: Capability[][] }) {
  const items = groups.flat();
  const filled = groups.filter((g) => g.length > 0).length;
  const hero = (
    <HeroCard
      label="Năng lực đã khai"
      value={String(items.length)}
      unit="mục"
      note={`${filled}/${KINDS.length} nhóm đã có dữ liệu`}
    />
  );
  return <ExpiryBoard items={items} hero={hero} />;
}

/** Chỉ số chấm cũng là mục năng lực nhưng có mục riêng, không đếm vào đây. */
async function loadGroups(signal: AbortSignal) {
  const [groups, facts] = await Promise.all([
    Promise.all(KINDS.map((k) => capabilityApi.list(k.value, signal))),
    factApi.list(signal),
  ]);
  const factIds = new Set(facts.map((f) => f.id));
  return groups.map((g) => g.filter((item) => !factIds.has(item.id)));
}

/** version đổi khi một mục được thêm, sửa hay xóa. Tải lỗi thì ẩn phần này, bảng bên dưới tự báo lỗi. */
export function CompanySummary({ version }: { version: number }) {
  const { data } = useQuery(`capability-summary|${version}`, loadGroups);
  return data ? <SummaryBlock groups={data} /> : null;
}
