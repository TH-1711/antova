import { GuardTag } from '@/components/GuardTag';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';

const STAMPS = { fatal: 'border-danger text-danger', other: 'border-warning text-warning' };

/** Câu trượt cổng chống bịa: nói vì sao và phải làm gì. Dấu này ở lại cả sau khi đã sửa và xác nhận. */
function GuardNotice({ requirement }: { requirement: Requirement }) {
  if (requirement.guardPassed) return null;
  return (
    <div className="rounded-control bg-danger/5 grid justify-items-start gap-2 p-3">
      <GuardTag />
      {requirement.guardReason && <p>{requirement.guardReason}</p>}
      <p className="text-muted">
        {requirement.edited
          ? 'Câu trích vẫn chưa được chứng minh. Đối chiếu trang gốc trước khi dùng.'
          : 'Đối chiếu trang gốc và sửa điều kiện rồi mới xác nhận được.'}
      </p>
    </div>
  );
}

/** Nội dung một yêu cầu: mức độ đóng như con dấu, điều kiện cỡ lớn, bản AI trích và căn cứ. */
export function RequirementDetails({ requirement, titleId }: { requirement: Requirement; titleId: string }) {
  const { name, condition, page, severity, confirmed, edited, originalName, originalCondition } = requirement;
  return (
    <div className="grid grid-cols-1 gap-3 wrap-break-word">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <h2 id={titleId} className="min-w-0 flex-1 basis-48 text-xl">
          {name}
        </h2>
        <span className={`shrink-0 -rotate-4 rounded-md border-2 px-2 py-0.5 text-sm font-bold tracking-wider uppercase ${STAMPS[severity === 'Gây loại' ? 'fatal' : 'other']}`}>
          {severity}
        </span>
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
      <p className="text-muted">Căn cứ: trang {page}</p>
      <GuardNotice requirement={requirement} />
      <div className="flex flex-wrap gap-2 empty:hidden" aria-live="polite">
        {confirmed && <Tag tone="success">Đã xác nhận</Tag>}
        {edited && <Tag tone="info">Đã sửa</Tag>}
      </div>
    </div>
  );
}
