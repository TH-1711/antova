import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { templateApi, type TemplateAlerts as Report } from '@/lib/templates';
import { useQuery } from '@/lib/useQuery';
import { TemplateAlertList } from './TemplateAlertList';

function NoChecks({ category }: { category: string }) {
  const [params] = useSearchParams();
  const templates = new URLSearchParams(params);
  templates.set('tab', 'templates');
  return (
    <EmptyState
      title={`Lĩnh vực ${category} chưa có mẫu được duyệt`}
      description="Soạn mẫu từ ca trượt rồi nhờ quản trị viên duyệt."
      action={<LinkButton to={`/risk-radar?${templates.toString()}`}>Mở Mẫu kiểm</LinkButton>}
    />
  );
}

/** Đã chạy mẫu mà không có cảnh báo. Không ghi "Đạt", vì chỉ những câu đã xác nhận và khớp mẫu được kiểm. */
function NoAlerts({ checked }: { checked: number }) {
  return checked === 0 ? (
    <EmptyState
      title="Không yêu cầu nào khớp mẫu đã duyệt"
      description="Mẫu không kiểm được gói này. Bạn vẫn cần tự đọc lại HSMT."
    />
  ) : (
    <EmptyState
      title="Mẫu không báo điểm nào"
      description="Chỉ các yêu cầu đã xác nhận được kiểm. Bạn vẫn cần tự đọc lại HSMT."
    />
  );
}

function Result({ report, tenderId }: { report: Report; tenderId: string }) {
  if (report.emptyReason === 'no_checks') return <NoChecks category={report.category} />;
  if (report.emptyReason === 'no_confirmed_requirements') {
    return (
      <EmptyState
        title="Chưa có yêu cầu nào được xác nhận"
        description="Mẫu chỉ chạy trên yêu cầu bạn đã xác nhận."
        action={<LinkButton to={`/tenders/${tenderId}/requirements`}>Xác nhận yêu cầu</LinkButton>}
      />
    );
  }
  return (
    <>
      <p className="text-muted text-sm">
        Gói {report.category} bản {report.packVersion}: {report.checked} mẫu có yêu cầu khớp.
      </p>
      {report.unconfirmed > 0 && (
        <p className="text-warning font-semibold">
          Còn {report.unconfirmed} yêu cầu chưa xác nhận nên chưa được kiểm.
        </p>
      )}
      {report.alerts.length > 0 ? (
        <TemplateAlertList alerts={report.alerts} tenderId={tenderId} />
      ) : (
        <NoAlerts checked={report.checked} />
      )}
    </>
  );
}

/** Chạy bản gói mới nhất cho gói đang chọn. Chấm theo luật, không gọi mô hình AI. */
export function TemplateAlerts({ bidId, tenderId }: { bidId: string; tenderId: string }) {
  const { data, error, reload } = useQuery(bidId, (signal) => templateApi.alerts(bidId, signal));
  return (
    <Panel title="Cảnh báo từ mẫu đã duyệt">
      <div aria-live="polite" className="grid gap-4">
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang chạy mẫu kiểm…
          </p>
        )}
        {data && !error && <Result report={data} tenderId={tenderId} />}
      </div>
    </Panel>
  );
}
