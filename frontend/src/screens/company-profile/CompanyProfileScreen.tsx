import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { BackLink } from '@/components/BackLink';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { CapabilitiesPanel } from './CapabilitiesPanel';
import { CompanySummary } from './CompanySummary';
import { GroupOverview } from './GroupOverview';
import { FactsPanel } from './FactsPanel';
import { FilesPanel } from './FilesPanel';
import { KINDS } from './kinds';

/** Hai mục ngoài các nhóm nhập tay. */
const EXTRA = [
  { value: 'facts', label: 'Chỉ số chấm hồ sơ', Panel: FactsPanel },
  { value: 'files', label: 'File minh chứng', Panel: FilesPanel },
] as const;

function ExtraLinks() {
  return (
    <div className="flex flex-wrap gap-2">
      {EXTRA.map((e) => (
        <LinkButton key={e.value} to={`/company?kind=${e.value}`}>
          {e.label}
        </LinkButton>
      ))}
    </div>
  );
}

/** Không chọn nhóm thì thấy bảng các nhóm; chọn rồi thì thấy đúng nhóm đó. */
export function CompanyProfileScreen() {
  const [params] = useSearchParams();
  const selected = params.get('kind');
  const extra = EXTRA.find((e) => e.value === selected);
  const kind = KINDS.find((k) => k.value === selected);
  const inGroup = Boolean(kind || extra);
  const [version, setVersion] = useState(0);

  return (
    <>
      {inGroup && <BackLink to="/company">Năng lực công ty</BackLink>}
      <PageHeader
        title={kind?.label ?? extra?.label ?? 'Năng lực công ty'}
        description="AI dùng các mục này để soạn hồ sơ và tìm chỗ còn thiếu."
        action={!inGroup && <ExtraLinks />}
      />
      {kind && <CapabilitiesPanel key={kind.value} kind={kind} onChanged={() => setVersion((v) => v + 1)} />}
      {extra && <extra.Panel />}
      {!inGroup && (
        <>
          <GroupOverview />
          <CompanySummary version={version} />
        </>
      )}
    </>
  );
}
