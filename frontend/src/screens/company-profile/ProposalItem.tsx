import { useState } from 'react';
import { Link } from 'react-router';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { metricOf, type CapabilityFile, type FactInput, type Proposal } from '@/lib/capabilities';
import { FactForm } from './FactForm';
import { formatValue } from './formatValue';

function draftOf(proposal: Proposal, fileId: string): FactInput | undefined {
  const metric = metricOf(proposal.field);
  if (!metric) return undefined;
  return {
    kind: metric.kind,
    field: metric.field,
    unit: metric.unit,
    value: proposal.value,
    name: proposal.name,
    detail: '',
    expiresOn: null,
    evidence: [{ fileId, page: proposal.page }],
    missingDocs: [],
  };
}

type Props = {
  proposal: Proposal;
  fileId: string;
  files: CapabilityFile[];
  open: boolean;
  onOpen: () => void;
  onClose: () => void;
};

/** Một đề xuất: xem căn cứ, rồi mở form điền sẵn để sửa và lưu. */
export function ProposalItem({ proposal, fileId, files, open, onOpen, onClose }: Props) {
  const [saved, setSaved] = useState(false);
  const label = metricOf(proposal.field)?.label ?? proposal.field;

  function finish() {
    setSaved(true);
    onClose();
  }

  return (
    <li className="grid min-w-0 gap-2 py-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="min-w-0 font-semibold wrap-break-word">
          {label}: <span className="tabular-nums">{formatValue(proposal.value, proposal.unit)}</span>
        </p>
        {proposal.scanned && <Tag tone="warning">Đọc từ bản scan</Tag>}
      </div>
      <p className="wrap-break-word">{proposal.name}</p>
      <p className="text-muted text-sm wrap-break-word">
        Trang {proposal.page}: “{proposal.quote}”
      </p>
      {saved && (
        <p className="text-success text-sm">
          Đã lưu. Vào <Link to="/company?kind=facts" className="underline">Chỉ số chấm hồ sơ</Link> để xác nhận.
        </p>
      )}
      {!saved && !open && (
        <div>
          <Button aria-label={`Xem và lưu ${label} ${proposal.name}`} onClick={onOpen}>
            Xem và lưu
          </Button>
        </div>
      )}
      {open && (
        <FactForm draft={draftOf(proposal, fileId)} files={files} onSaved={finish} onCancel={onClose} />
      )}
    </li>
  );
}
