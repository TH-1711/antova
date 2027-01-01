import type { ReactNode } from 'react';
import { Icon } from '@/components/Icon';
import { SourceLink } from '@/components/SourceLink';
import type { RiskExplanation, RiskWarning } from '@/lib/risks';

const SEVERITIES = {
  HIGH: { label: 'Cao', icon: 'alert', chip: 'bg-danger/10 text-danger' },
  MEDIUM: { label: 'Trung bình', icon: 'clock', chip: 'bg-warning/10 text-warning' },
  LOW: { label: 'Thấp', icon: 'help', chip: 'bg-canvas text-muted' },
} as const;

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-muted text-sm">{label}</dt>
      <dd className="wrap-anywhere">{children}</dd>
    </div>
  );
}

function RequirementLink({ tenderId }: { tenderId: string }) {
  return (
    <p>
      <SourceLink to={`/tenders/${tenderId}/requirements`}>Xem yêu cầu</SourceLink>
    </p>
  );
}

function ShortDetail({ warning: w, tenderId }: { warning: RiskWarning; tenderId?: string }) {
  const columns = tenderId ? 'md:grid-cols-2' : 'md:grid-cols-3';
  return (
    <dl className={`bg-canvas rounded-control m-2 grid gap-3 p-4 ${columns}`}>
      <Field label="Cần kiểm tra">{w.detail}</Field>
      {tenderId && <Field label="Mức hậu quả">{SEVERITIES[w.severity].label}</Field>}
      <Field label="Ca từng trượt">{w.lossCaseTitle}</Field>
      <Field label={`Câu trích trong HSMT, trang ${w.page}`}>
        <p className="italic">“{w.quote}”</p>
        {tenderId && <RequirementLink tenderId={tenderId} />}
      </Field>
    </dl>
  );
}

type ExplainedProps = { warning: RiskWarning; explanation: RiskExplanation; tenderId?: string };

function ExplainedDetail({ warning: w, explanation, tenderId }: ExplainedProps) {
  const { lossCase, requirement, sameCategory } = explanation;
  return (
    <dl className="bg-canvas rounded-control m-2 grid gap-3 p-4 md:grid-cols-2">
      <Field label="Cần kiểm tra">{w.detail}</Field>
      <Field label="Mức hậu quả">{SEVERITIES[w.severity].label}</Field>
      <Field label="Ca từng trượt">
        <p className="font-semibold">{lossCase.title}</p>
        <p className="text-muted text-sm">
          {lossCase.category}, {sameCategory ? 'cùng' : 'khác'} lĩnh vực với gói này
        </p>
      </Field>
      <Field label="Lý do trượt">{lossCase.reason}</Field>
      <Field label="Bài học">{lossCase.lesson}</Field>
      <Field label={`Câu trích trong HSMT, trang ${w.page}`}>
        <p className="italic">“{w.quote}”</p>
        {requirement && <p className="text-muted text-sm">Câu trích khớp với yêu cầu “{requirement.name}”.</p>}
        {tenderId && <RequirementLink tenderId={tenderId} />}
      </Field>
    </dl>
  );
}

/** Một dòng cho mỗi cảnh báo, bấm mở để xem ca cũ và căn cứ. */
function RiskRow({ warning: w, tenderId }: { warning: RiskWarning; tenderId?: string }) {
  const { label, icon, chip } = SEVERITIES[w.severity];
  return (
    <li className="min-w-0">
      <details className="group">
        <summary className="hover:bg-wash flex min-h-11 cursor-pointer flex-wrap items-center gap-3 px-2 py-2">
          <span className={`flex w-32 items-center gap-2 rounded-full px-3 py-0.5 text-sm font-semibold ${chip}`}>
            <Icon name={icon} />
            {label}
          </span>
          <span className="min-w-0 flex-1 basis-52 font-semibold wrap-anywhere">{w.title}</span>
          <span className="text-muted text-sm">Trang {w.page}</span>
          <span className="text-primary text-sm font-semibold group-open:hidden">Xem chi tiết</span>
          <span className="text-primary hidden text-sm font-semibold group-open:inline">Thu gọn</span>
        </summary>
        {w.explanation ? (
          <ExplainedDetail warning={w} explanation={w.explanation} tenderId={tenderId} />
        ) : (
          <ShortDetail warning={w} tenderId={tenderId} />
        )}
      </details>
    </li>
  );
}

/** Có tenderId thì mỗi cảnh báo ghi mức hậu quả và link sang yêu cầu của gói, kể cả khi không có giải thích. */
export function RiskCards({ warnings, tenderId }: { warnings: RiskWarning[]; tenderId?: string }) {
  return (
    <ul aria-label="Cảnh báo rủi ro" className="divide-line border-line grid divide-y border-t">
      {warnings.map((warning) => (
        <RiskRow key={warning.id} warning={warning} tenderId={tenderId} />
      ))}
    </ul>
  );
}
