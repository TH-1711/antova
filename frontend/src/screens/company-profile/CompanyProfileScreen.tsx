import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { CapabilitiesPanel } from './CapabilitiesPanel';
import { CompanySummary } from './CompanySummary';
import { FactsPanel } from './FactsPanel';
import { FilesPanel } from './FilesPanel';
import { KINDS } from './kinds';

/** Hai mục ngoài các nhóm nhập tay. */
const EXTRA = [
  { value: 'facts', label: 'Chỉ số chấm hồ sơ', Panel: FactsPanel },
  { value: 'files', label: 'File minh chứng', Panel: FilesPanel },
] as const;

export function CompanyProfileScreen() {
  const [params] = useSearchParams();
  const selected = params.get('kind');
  const extra = EXTRA.find((e) => e.value === selected);
  const kind = KINDS.find((k) => k.value === selected) ?? KINDS[0];
  const active = extra?.value ?? kind.value;
  const [version, setVersion] = useState(0);

  return (
    <>
      <PageHeader title="Năng lực công ty" description="AI dùng các mục này để soạn hồ sơ và tìm chỗ còn thiếu." />
      <CompanySummary version={version} />
      <TabLinks
        label="Nhóm năng lực"
        tabs={[...KINDS, ...EXTRA].map(({ value, label }) => ({
          to: `/company?kind=${value}`,
          label,
          active: value === active,
        }))}
      />
      {extra ? (
        <extra.Panel />
      ) : (
        <CapabilitiesPanel key={kind.value} kind={kind} onChanged={() => setVersion((v) => v + 1)} />
      )}
    </>
  );
}
