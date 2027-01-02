import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { PreferenceNote } from '@/components/PreferenceNote';
import { Tag } from '@/components/Tag';
import type { Tender } from '@/lib/api';
import { matchApi, type Match } from '@/lib/matching';
import { useQuery } from '@/lib/useQuery';

function Verdict({ score, reasons, hasProfile, preference }: Match & { hasProfile: boolean }) {
  if (!hasProfile) {
    return (
      <div className="grid justify-items-start gap-3">
        <p>Bạn chưa khai khẩu vị nên chưa so được gói này.</p>
        <PreferenceNote preference={preference} />
        <LinkButton to="/tenders?dialog=taste">Khai khẩu vị</LinkButton>
      </div>
    );
  }
  if (reasons.length === 0) {
    return (
      <div className="grid gap-1">
        <p className="font-semibold">Hợp khẩu vị. Điểm mẫu: {score}/100.</p>
        <PreferenceNote preference={preference} />
      </div>
    );
  }
  return (
    <div>
      <p className="font-semibold">Gói bị loại vì:</p>
      <ul className="text-danger list-disc pl-5">
        {reasons.map((r) => (
          <li key={r}>{r}</li>
        ))}
      </ul>
    </div>
  );
}

export function MatchPanel({ tender }: { tender: Tender }) {
  const { data, error, reload } = useQuery(tender.id, () => matchApi.of(tender));
  return (
    <Panel title="So với khẩu vị" action={<Tag tone="warning">Dữ liệu mẫu</Tag>}>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang so với khẩu vị…</p>}
      {data && <Verdict {...data} />}
    </Panel>
  );
}
