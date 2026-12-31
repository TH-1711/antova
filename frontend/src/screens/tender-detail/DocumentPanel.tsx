import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { FilePicker } from '@/components/FilePicker';
import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { aiHubApi, type TenderDocument } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { toPagedText } from './pagedText';
import { useHsmtText } from './useHsmtText';

function describe({ pageCount, updatedAt }: TenderDocument) {
  if (pageCount === 0 || !updatedAt) return 'Chưa nạp HSMT. AI thật chỉ đọc được phần chữ bạn nạp ở đây.';
  return `Đã nạp ${pageCount} trang có chữ, lúc ${formatDateTime(updatedAt)}.`;
}

export function DocumentPanel({ tenderId }: { tenderId: string }) {
  const [open, setOpen] = useState(false);
  const { data, error, reload } = useQuery(tenderId, (signal) => aiHubApi.document(tenderId, signal));
  // Chưa nạp gì thì mở sẵn form, vì đây là việc đầu tiên phải làm với gói thầu.
  const empty = data?.pageCount === 0;

  return (
    <Panel
      title="Nội dung HSMT"
      action={!open && !empty && data && <Button onClick={() => setOpen(true)}>Nạp lại HSMT</Button>}
    >
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && (
        <p role="status" className="text-muted">
          Đang tải nội dung HSMT…
        </p>
      )}
      {data && <p role="status">{describe(data)}</p>}
      {(open || empty) && (
        <DocumentForm
          tenderId={tenderId}
          onCancel={empty ? undefined : () => setOpen(false)}
          onSaved={() => {
            setOpen(false);
            reload();
          }}
        />
      )}
    </Panel>
  );
}

type FormProps = { tenderId: string; onSaved: () => void; onCancel?: () => void };

function DocumentForm({ tenderId, onSaved, onCancel }: FormProps) {
  const { pending, error, run } = useAction();
  const { text, setText, picked, read } = useHsmtText();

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
      <FilePicker
        picked={picked}
        onPick={([file]) => {
          if (file) void run(() => read(file));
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
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang nạp…">
          Lưu nội dung HSMT
        </Button>
        {onCancel && <Button onClick={onCancel}>Bỏ thay đổi</Button>}
      </div>
    </form>
  );
}
