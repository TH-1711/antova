import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { SelectField } from '@/components/SelectField';
import { sendOnEnter } from '@/lib/sendOnEnter';
import type { useQuestions } from '@/lib/useQuestions';

export type BidOption = { id: string; tender: { code: string; name: string } };

type Props = {
  chat: ReturnType<typeof useQuestions>;
  bids: readonly BidOption[];
  bidId: string;
  onChoose: (id: string) => void;
};

/** Ô hỏi TovaBot kiểu khung chat: câu hỏi ở trên, gói đang hỏi và nút gửi ở dưới. */
export function Composer({ chat, bids, bidId, onChoose }: Props) {
  return (
    <form
      className="border-line bg-surface shadow-panel focus-within:border-primary grid grid-cols-[minmax(0,1fr)] gap-2 rounded-panel border p-3"
      onSubmit={(e) => {
        e.preventDefault();
        void chat.onAsk();
      }}
    >
      {chat.error && (
        <Alert action={!chat.loaded && <Button onClick={chat.reload}>Tải lại</Button>}>{chat.error}</Alert>
      )}
      <textarea
        aria-label="Câu hỏi"
        placeholder="Hỏi TovaBot về gói thầu, hồ sơ…"
        required
        maxLength={1000}
        rows={2}
        value={chat.text}
        onChange={(e) => chat.onTextChange(e.target.value)}
        onKeyDown={sendOnEnter(chat.running)}
        className="w-full resize-none bg-transparent px-2 py-1 text-base outline-none"
      />
      <div className="flex items-center justify-between gap-3">
        <span className="text-primary shrink-0 pl-2">
          <Icon name="sparkles" />
        </span>
        <SelectField
          label="Hỏi về gói"
          variant="bare"
          value={bidId}
          onChange={(e) => onChoose(e.target.value)}
          options={bids.map((b) => ({ value: b.id, label: `${b.tender.code}: ${b.tender.name}` }))}
        />
        <Button type="submit" variant="primary" busy={chat.running} busyLabel="Đang trả lời…" aria-label="Gửi câu hỏi">
          <Icon name="send" />
        </Button>
      </div>
    </form>
  );
}
