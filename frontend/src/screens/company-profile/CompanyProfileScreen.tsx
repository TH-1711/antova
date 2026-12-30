import { useSearchParams } from 'react-router';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { CapabilitiesPanel } from './CapabilitiesPanel';
import { KINDS } from './kinds';

export function CompanyProfileScreen() {
  const [params] = useSearchParams();
  const kind = KINDS.find((k) => k.value === params.get('kind')) ?? KINDS[0];

  return (
    <>
      <PageHeader title="Năng lực công ty" description="AI dùng các mục này để soạn hồ sơ và tìm chỗ còn thiếu." />
      <TabLinks
        label="Nhóm năng lực"
        tabs={KINDS.map((k) => ({ to: `/company?kind=${k.value}`, label: k.label, active: k === kind }))}
      />
      <CapabilitiesPanel key={kind.value} kind={kind} />
    </>
  );
}
