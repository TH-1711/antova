import { useState } from 'react';
import type { Bid } from '@/lib/bids';
import { lossTitle, type LostChoice } from '@/lib/lossReasons';
import { riskApi, type LossCause, type LossSource } from '@/lib/risks';
import { useSubmit } from '@/lib/useSubmit';

/** Giá trị của ô chọn khi yêu cầu bị trượt không có trong danh sách đã trích. */
export const OTHER = 'OTHER';

const textOf = (form: FormData, name: string) => String(form.get(name) ?? '').trim();

/** Căn cứ chỉ gửi khi đã nhập ít nhất một ô, để backend báo đúng ô còn thiếu. */
function sourceOf(form: FormData): LossSource | undefined {
  const document = textOf(form, 'sourceDocument');
  const quote = textOf(form, 'sourceQuote');
  const page = textOf(form, 'sourcePage');
  if (!document && !quote && !page) return undefined;
  return { document, quote, page: page ? Number(page) : null };
}

/** Form lý do trượt. Lý do điền sẵn từ bộ chấm, nhưng không đè lên chữ người dùng đã sửa. */
export function useLossForm(bid: Bid, choices: LostChoice[], onSaved: () => void) {
  const [cause, setCause] = useState<LossCause | ''>('');
  const [chosen, setChosen] = useState(choices[0]?.requirement.id ?? OTHER);
  const choice = choices.find((c) => c.requirement.id === chosen);
  const [edited, setEdited] = useState<string | null>(null);
  // Lời của bộ chấm chỉ là lý do trượt khi nó báo chưa đạt.
  const failed = cause !== 'PRICE' && choice?.status === 'khong_dat';
  const reason = edited ?? (failed ? choice.reason : '');

  const form = useSubmit(async (data) => {
    const manual = cause !== 'PRICE' && !choice;
    const requirementName = manual ? textOf(data, 'requirementName') : undefined;
    const subject = cause === 'PRICE' ? 'Thua giá' : (choice?.requirement.name ?? requirementName ?? '');
    await riskApi.createLossCase({
      title: lossTitle(bid.tender.name, subject),
      category: bid.tender.category,
      reason: reason.trim(),
      lesson: textOf(data, 'lesson'),
      bidId: bid.id,
      cause: cause || undefined,
      requirementId: cause === 'PRICE' ? undefined : choice?.requirement.id,
      requirementName,
      requirementGroup: manual ? textOf(data, 'requirementGroup') : undefined,
      missedClarification: data.get('missedClarification') === 'on',
      source: sourceOf(data),
    });
    onSaved();
  });

  return { ...form, cause, setCause, chosen, setChosen, choice, reason, setReason: setEdited };
}
