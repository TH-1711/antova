import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { requirementFieldLabel } from '@/lib/requirementFields';

/** Nội dung một yêu cầu: nhãn mức độ, điều kiện cỡ lớn, bản AI trích và căn cứ. */
export function RequirementDetails({ requirement, titleId }: { requirement: Requirement; titleId: string }) {
  const { name, condition, page, severity, field, confirmed, edited, originalName, originalCondition, originalField } = requirement;
  return (
    <div className="grid grid-cols-1 gap-3 wrap-break-word">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 id={titleId} className="min-w-0 flex-1 basis-48 text-xl">
          {name}
        </h2>
        <Tag tone={severity === 'Gây loại' ? 'danger' : 'warning'}>{severity}</Tag>
      </div>
      <div className="border-line grid gap-1 border-y py-3">
        <p className="text-muted">Điều kiện</p>
        <p className="text-2xl font-bold whitespace-pre-wrap">{condition}</p>
        {edited && (
          <p className="text-muted text-sm whitespace-pre-wrap">
            AI trích: {originalName} · {originalCondition}
          </p>
        )}
      </div>
      <div className="grid gap-1">
        <p>
          <span className="text-muted">Loại yêu cầu:</span> {requirementFieldLabel(field)}
        </p>
        {edited && originalField !== field && (
          <p className="text-muted text-sm">AI chọn: {requirementFieldLabel(originalField)}</p>
        )}
      </div>
      <p className="text-muted">Căn cứ: trang {page}</p>
      <div className="flex flex-wrap gap-2 empty:hidden" aria-live="polite">
        {confirmed && <Tag tone="success">Đã xác nhận</Tag>}
        {edited && <Tag tone="info">Đã sửa</Tag>}
      </div>
    </div>
  );
}
