import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { aiHubApi, type TenderDocument } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { toPagedText } from './pagedText';

function describe({ pageCount, updatedAt }: TenderDocument) {
  if (pageCount === 0 || !updatedAt) return 'Chưa nạp HSMT. AI thật chỉ đọc được phần chữ bạn nạp ở đây.';
  return `Đã nạp ${pageCount} trang có chữ, lúc ${formatDateTime(updatedAt)}.`;
}

export function DocumentPanel({ tenderId }: { tenderId: string }) {
  const [open, setOpen] = useState(false);
  const { data, error, reload } = useQuery(tenderId, (signal) => aiHubApi.document(tenderId, signal));

  return (
    <Panel
      title="Nội dung HSMT"
      action={!open && data && <Button onClick={() => setOpen(true)}>{data.pageCount > 0 ? 'Nạp lại HSMT' : 'Nạp HSMT'}</Button>}
    >
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {data && <p role="status">{describe(data)}</p>}
      {open && (
        <DocumentForm
          tenderId={tenderId}
          onCancel={() => setOpen(false)}
          onSaved={() => {
            setOpen(false);
            reload();
          }}
        />
      )}
    </Panel>
  );
}

type FormProps = { tenderId: string; onSaved: () => void; onCancel: () => void };

function DocumentForm({ tenderId, onSaved, onCancel }: FormProps) {
  const [text, setText] = useState('');
  const { pending, error, run } = useAction();

  async function save() {
    if (await run(() => aiHubApi.saveDocument(tenderId, toPagedText(text)))) onSaved();
  }

  return (
    <form
      className="mt-4 grid gap-4"
      onSubmit={(e) => {
        e.preventDefault();
        void save();
      }}
    >
      {error && <Alert>{error}</Alert>}
      <TextField
        label="Chọn file chữ (.txt)"
        type="file"
        accept=".txt,text/plain"
        hint="Chưa đọc được PDF. Xuất PDF ra .txt trước, ví dụ bằng pdftotext."
        onChange={(e) => {
          const file = e.target.files?.[0];
          if (file) void run(async () => setText(await file.text()));
        }}
      />
      <TextAreaField
        label="Hoặc dán nội dung"
        rows={8}
        required
        value={text}
        onChange={(e) => setText(e.target.value)}
        hint="Đặt dòng === Trang 5 === trước mỗi trang để AI dẫn đúng số trang."
      />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" busy={pending} busyLabel="Đang nạp…">
          Lưu nội dung HSMT
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
