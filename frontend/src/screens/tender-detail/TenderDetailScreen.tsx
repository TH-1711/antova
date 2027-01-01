import { useState } from 'react';
import { useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { api } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { DocumentPanel } from './DocumentPanel';
import { MatchPanel } from './MatchPanel';
import { RequirementsPanel } from './RequirementsPanel';
import { TenderFacts } from './TenderFacts';
import { TenderHeader } from './TenderHeader';

export function TenderDetailScreen() {
  const { tenderId = '' } = useParams();
  const { data: tender, error, reload } = useQuery(tenderId, (signal) => api.tender(tenderId, signal));
  const [saves, setSaves] = useState(0);

  return (
    <>
      <BackLink to="/tenders">Thông tin thầu</BackLink>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!tender && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải gói thầu…
        </p>
      )}
      {tender && (
        <>
          <TenderHeader tender={tender} />
          <TenderFacts tender={tender} />
          <MatchPanel tender={tender} />
          <DocumentPanel tenderId={tender.id} onSaved={() => setSaves((n) => n + 1)} />
          {/* Lưu HSMT thì máy chủ tự trích, nên dựng lại khối để hỏi lần trích mới. */}
          <RequirementsPanel key={saves} tenderId={tender.id} />
        </>
      )}
    </>
  );
}
