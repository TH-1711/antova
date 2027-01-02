import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { knowledgeApi } from '@/lib/consultations';
import { useQuery } from '@/lib/useQuery';
import { useSubmit } from '@/lib/useSubmit';
import { KnowledgeItem } from './KnowledgeItem';

type FormProps = { departmentId: string; onAdded: () => void };

function AddForm({ departmentId, onAdded }: FormProps) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const text = (name: string) => String(form.get(name) ?? '');
    await knowledgeApi.add(departmentId, {
      title: text('title'),
      content: text('content'),
      expiresOn: text('expiresOn') || null,
    });
    onAdded();
  });
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="border-line grid gap-3 border-t pt-3">
      <div className="grid gap-3 sm:grid-cols-[minmax(0,1fr)_12rem]">
        <TextField
          label="Tên tài liệu"
          name="title"
          required
          maxLength={200}
          hint="Trùng tên thì thành phiên bản mới."
          error={fields.title}
        />
        <TextField label="Hết hiệu lực" name="expiresOn" type="date" />
      </div>
      <TextAreaField label="Nội dung" name="content" rows={5} required maxLength={40000} error={fields.content} />
      {error && <Alert>{error}</Alert>}
      <div>
        <Button type="submit" busy={pending}>
          Tải lên chờ duyệt
        </Button>
      </div>
    </form>
  );
}

/** Kho nghiệp vụ của phòng đang chọn. Chỉ người trong phòng và Bid Manager mở được. */
export function KnowledgePanel({ departmentId }: { departmentId: string }) {
  const { data, error, reload } = useQuery(`knowledge:${departmentId}`, (signal) =>
    knowledgeApi.list(departmentId, signal),
  );
  // Tải lên xong thì đổi key để form trống lại.
  const [round, setRound] = useState(0);
  const added = () => {
    setRound((n) => n + 1);
    reload();
  };
  return (
    <Panel title="Kho nghiệp vụ của phòng">
      <div className="grid gap-3">
        {error && <Alert>{error}</Alert>}
        {!data && !error && <p role="status">Đang tải tài liệu…</p>}
        {data?.length === 0 && <p className="text-muted">Chưa có tài liệu nào.</p>}
        <ul className="divide-line grid divide-y">
          {data?.map((d) => (
            <KnowledgeItem key={d.id} document={d} onChanged={reload} />
          ))}
        </ul>
        {data && <AddForm key={round} departmentId={departmentId} onAdded={added} />}
      </div>
    </Panel>
  );
}
