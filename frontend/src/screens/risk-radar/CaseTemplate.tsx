import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { Button } from '@/components/Button';
import type { LossCase } from '@/lib/risks';
import { templateApi } from '@/lib/templates';
import { TemplateForm } from './TemplateForm';

/** Soạn mẫu kiểm ngay tại một ca trượt. */
export function CaseTemplate({ lossCase }: { lossCase: LossCase }) {
  const [writing, setWriting] = useState(false);
  const [saved, setSaved] = useState(false);
  const [params] = useSearchParams();
  const templates = new URLSearchParams(params);
  templates.set('tab', 'templates');

  if (writing) {
    return (
      <TemplateForm
        onSave={(content) => templateApi.create(lossCase.id, content)}
        onSaved={() => {
          setWriting(false);
          setSaved(true);
        }}
        onCancel={() => setWriting(false)}
      />
    );
  }
  return (
    <div className="flex flex-wrap items-center gap-3">
      <Button
        aria-label={`Soạn mẫu từ ${lossCase.title}`}
        onClick={() => {
          setSaved(false);
          setWriting(true);
        }}
      >
        Soạn mẫu
      </Button>
      <p role="status" className="text-success empty:hidden">
        {saved && 'Đã lưu bản nháp.'}
      </p>
      {saved && (
        <Link to={`/risk-radar?${templates.toString()}`} className="text-primary font-semibold underline">
          Xem ở Mẫu kiểm
        </Link>
      )}
    </div>
  );
}
