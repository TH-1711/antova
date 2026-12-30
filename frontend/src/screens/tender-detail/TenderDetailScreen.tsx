import { Link, useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DescriptionList } from '@/components/DescriptionList';
import { Icon } from '@/components/Icon';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { api } from '@/lib/api';
import { daysLeft, formatDateTime, formatMoney } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { BidAction } from './BidAction';
import { DocumentPanel } from './DocumentPanel';
import { RequirementsPanel } from './RequirementsPanel';

export function TenderDetailScreen() {
  const { tenderId = '' } = useParams();
  const { data: tender, error, reload } = useQuery(tenderId, (signal) => api.tender(tenderId, signal));

  return (
    <>
      <Link to="/tenders" className="text-primary inline-flex items-center gap-2 font-semibold hover:underline">
        <Icon name="back" />
        Thông tin thầu
      </Link>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!tender && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải gói thầu…
        </p>
      )}
      {tender && (
        <>
          <PageHeader title={tender.name} description={tender.code} action={<BidAction tenderId={tender.id} />} />
          <Panel title="Thông tin chung">
            <DescriptionList
              items={[
                { term: 'Chủ đầu tư', value: tender.investor },
                { term: 'Lĩnh vực', value: tender.category },
                { term: 'Địa bàn', value: tender.province },
                { term: 'Giá gói', value: formatMoney(tender.estimatedPrice) },
                {
                  term: 'Đóng thầu',
                  value: `${formatDateTime(tender.closingAt)} (${daysLeft(tender.closingAt)})`,
                },
              ]}
            />
          </Panel>
          <DocumentPanel tenderId={tender.id} />
          <RequirementsPanel tenderId={tender.id} />
        </>
      )}
    </>
  );
}
