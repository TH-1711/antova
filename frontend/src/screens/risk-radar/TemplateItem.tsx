import { useState } from 'react';
import { Button } from '@/components/Button';
import { CategoryIcon } from '@/components/CategoryIcon';
import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import { conditionLabel, templateApi, type Template } from '@/lib/templates';
import { TemplateForm } from './TemplateForm';
import { TemplateReview } from './TemplateReview';

const STATUSES = {
  DRAFT: { label: 'Chờ duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã duyệt', tone: 'success' },
  REJECTED: { label: 'Không duyệt', tone: 'danger' },
} as const;

function TemplateSummary({ template: t }: { template: Template }) {
  const { label, tone } = STATUSES[t.status];
  return (
    <div className="flex min-w-0 items-start gap-3">
      <CategoryIcon category={t.category} />
      <div className="grid min-w-0 flex-1 gap-1">
        <div className="flex flex-wrap items-center gap-3">
          <h3 className="min-w-0 font-semibold wrap-anywhere">{t.title}</h3>
          <Tag tone={tone}>{label}</Tag>
        </div>
        <p>{conditionLabel(t)}</p>
        <p className="text-muted text-sm wrap-anywhere">
          {t.category} · Từ ca “{t.lossCaseTitle}”{t.lossCaseId === null && ' (ca đã xóa)'} · Soạn{' '}
          {formatDateTime(t.createdAt)}
        </p>
        {t.note && <p className="text-muted text-sm wrap-anywhere">Ghi chú duyệt: {t.note}</p>}
      </div>
    </div>
  );
}

type Props = { template: Template; canReview: boolean; onChanged: () => void };

/** Một mẫu kiểm. Mẫu chưa duyệt thì ai cũng sửa được. */
export function TemplateItem({ template, canReview, onChanged }: Props) {
  const [editing, setEditing] = useState(false);

  function saved() {
    setEditing(false);
    onChanged();
  }

  const edit = template.status !== 'APPROVED' && (
    <Button aria-label={`Sửa ${template.title}`} onClick={() => setEditing(true)}>
      Sửa
    </Button>
  );

  return (
    <li className="grid gap-3 py-4">
      <TemplateSummary template={template} />
      {editing && (
        <TemplateForm
          initial={template}
          onSave={(content) => templateApi.update(template.id, content)}
          onSaved={saved}
          onCancel={() => setEditing(false)}
        />
      )}
      {!editing && canReview && (
        <TemplateReview key={template.status} template={template} onReviewed={onChanged}>
          {edit}
        </TemplateReview>
      )}
      {!editing && !canReview && edit && <div>{edit}</div>}
    </li>
  );
}
