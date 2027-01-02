import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import type { Bid } from '@/lib/bids';
import { CAUSES, choiceLabel, type LostChoice } from '@/lib/lossReasons';
import type { LossCause } from '@/lib/risks';
import { REQUIREMENT_GROUPS } from '@/lib/templates';
import { OTHER, useLossForm } from './useLossForm';

/** Nguyên nhân và nhóm quyết định gói sau được nhắc thế nào, nên phải chọn, không để sẵn một giá trị. */
const NO_CAUSE = { value: '', label: 'Chọn nguyên nhân' };
const NO_GROUP = { value: '', label: 'Chọn nhóm yêu cầu' };

type Fields = Record<string, string>;

/** Yêu cầu bị rớt: chọn từ danh sách đã trích, hoặc tự nhập khi bước trích bỏ sót. */
function RequirementPicker({ form, choices }: { form: ReturnType<typeof useLossForm>; choices: LostChoice[] }) {
  const { choice, chosen, setChosen, fields } = form;
  const options = [
    ...choices.map((c) => ({ value: c.requirement.id, label: choiceLabel(c) })),
    { value: OTHER, label: 'Yêu cầu khác, không có trong danh sách' },
  ];
  return (
    <>
      <SelectField
        label="Trượt ở yêu cầu nào"
        options={options}
        value={chosen}
        onChange={(e) => setChosen(e.target.value)}
      />
      {choice ? (
        <p className="bg-canvas rounded-control p-3 wrap-anywhere">
          <span className="text-muted block text-sm">HSMT đòi, trang {choice.requirement.page}</span>
          {choice.requirement.condition}
        </p>
      ) : (
        <div className="grid items-start gap-4 sm:grid-cols-2">
          <TextField
            label="Tên yêu cầu"
            name="requirementName"
            maxLength={300}
            required
            error={fields.requirementName}
          />
          <SelectField label="Nhóm yêu cầu" name="requirementGroup" required options={[NO_GROUP, ...REQUIREMENT_GROUPS]} />
        </div>
      )}
    </>
  );
}

/** Có văn bản thì AI được phép yêu cầu sửa bản nháp, không có thì chỉ gợi ý. */
function SourceFields({ fields }: { fields: Fields }) {
  const wrong = Object.keys(fields).some((name) => name.startsWith('source'));
  return (
    // Trình duyệt không báo lỗi được ở ô đang bị ẩn, nên mở phần này ra khi có ô nhập sai.
    <details open={wrong || undefined} onInvalidCapture={(e) => (e.currentTarget.open = true)}>
      <summary className="text-primary min-h-11 cursor-pointer py-2 font-semibold">
        Thêm căn cứ từ thông báo kết quả (không bắt buộc)
      </summary>
      <div className="grid gap-4 pt-2">
        <div className="grid items-start gap-4 sm:grid-cols-[1fr_8rem]">
          <TextField label="Tên văn bản" name="sourceDocument" maxLength={300} error={fields['source.document']} />
          <TextField
            label="Trang"
            name="sourcePage"
            inputMode="numeric"
            pattern="[1-9][0-9]{0,4}"
            title="Chỉ nhập số trang, ví dụ 2"
            error={fields['source.page']}
          />
        </div>
        <TextAreaField
          label="Câu trong văn bản nói vì sao trượt"
          name="sourceQuote"
          maxLength={2000}
          error={fields['source.quote']}
        />
      </div>
    </details>
  );
}

type Props = { bid: Bid; choices: LostChoice[]; onSaved: () => void; onCancel: () => void };

export function LossReasonForm({ bid, choices, onSaved, onCancel }: Props) {
  const form = useLossForm(bid, choices, onSaved);
  const { cause, fields } = form;
  return (
    <form onSubmit={form.onSubmit} className="grid gap-4">
      {form.error && <Alert>{form.error}</Alert>}
      <div className="grid gap-1.5">
        <SelectField
          label="Vì sao trượt"
          required
          options={[NO_CAUSE, ...CAUSES]}
          value={cause}
          onChange={(e) => form.setCause(e.target.value as LossCause)}
        />
        <p className="text-muted text-sm">{CAUSES.find((c) => c.value === cause)?.hint}</p>
      </div>
      {cause !== 'PRICE' && <RequirementPicker form={form} choices={choices} />}
      <TextAreaField
        label={cause === 'PRICE' ? 'Cụ thể vì sao thua giá' : 'Cụ thể thiếu gì'}
        value={form.reason}
        onChange={(e) => form.setReason(e.target.value)}
        maxLength={1000}
        required
        hint="Điền sẵn khi bộ chấm đã báo chưa đạt. Sửa lại cho đúng thực tế."
        error={fields.reason}
      />
      <TextAreaField
        label="Cách né lần sau"
        name="lesson"
        maxLength={1000}
        required
        hint="Viết thành việc phải làm, ví dụ “Tìm đối tác liên danh có hợp đồng đạt ngưỡng của HSMT”."
        error={fields.lesson}
      />
      <label className="flex min-h-11 items-center gap-3">
        <input type="checkbox" name="missedClarification" className="accent-primary size-5" />
        Có yêu cầu làm rõ mà công ty không trả lời kịp
      </label>
      <SourceFields fields={fields} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={form.pending} busyLabel="Đang lưu…">
          Lưu lý do trượt
        </Button>
        <Button onClick={onCancel}>Để sau</Button>
      </div>
    </form>
  );
}
