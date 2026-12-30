import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import type { Requirement } from '@/lib/api';

type Props = { tenderId: string; requirements: Requirement[] };

export function ExtractionSummary({ tenderId, requirements }: Props) {
  const fatal = requirements.filter((r) => r.severity === 'Gây loại').length;
  const confirmed = requirements.filter((r) => r.confirmed).length;
  return (
    <div className="rounded-control border-line bg-wash flex flex-wrap items-center justify-between gap-3 border p-4">
      <p>
        <strong className="block text-lg">Trích được {requirements.length} yêu cầu</strong>
        <span className="text-muted">
          {fatal} gây loại · đã xác nhận {confirmed}
        </span>
      </p>
      <div className="flex flex-wrap gap-3">
        <LinkButton to={`/tenders/${tenderId}/dossier`}>Xem bảng hồ sơ</LinkButton>
        <LinkButton to={`/tenders/${tenderId}/requirements`} variant="primary">
          Xác nhận yêu cầu
          <Icon name="next" />
        </LinkButton>
      </div>
    </div>
  );
}
