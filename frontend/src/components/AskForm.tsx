import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { sendOnEnter } from '@/lib/sendOnEnter';

type Props = {
  text: string;
  onTextChange: (text: string) => void;
  onAsk: () => Promise<void>;
  running: boolean;
  loaded: boolean;
  error: string;
  /** Tải lại danh sách câu hỏi. */
  reload: () => void;
};

/** Ô đặt câu hỏi cho TovaBot, kèm lỗi gửi và lỗi tải câu hỏi. */
export function AskForm({ text, onTextChange, onAsk, running, loaded, error, reload }: Props) {
  return (
    <form
      className="grid gap-3"
      onSubmit={(e) => {
        e.preventDefault();
        void onAsk();
      }}
    >
      {error && <Alert action={!loaded && <Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      <TextAreaField
        label="Câu hỏi"
        required
        maxLength={1000}
        hint="Ví dụ: Bảo lãnh dự thầu cần hiệu lực bao nhiêu ngày?"
        value={text}
        onChange={(e) => onTextChange(e.target.value)}
        onKeyDown={sendOnEnter(running)}
      />
      <div>
        <Button type="submit" variant="primary" busy={running} busyLabel="TovaBot đang trả lời…">
          Gửi câu hỏi
        </Button>
      </div>
    </form>
  );
}
