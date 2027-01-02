import { progressOf, stageOf, type Execution } from '@/lib/bidStage';
import { hubLink, stuckOf } from '@/lib/hubs';

export type NextStep = { text: string; action?: { label: string; to: string } };

/** Suy việc kế tiếp từ giai đoạn của gói và số task đã duyệt. */
export function nextStepOf(row: Execution): NextStep {
  const { id } = row.bid;
  const stage = stageOf(row).name;
  if (stage === 'Chờ kết quả') return { text: 'Chờ kết quả lựa chọn nhà thầu' };
  if (stage === 'Trúng thầu') return { text: 'Gói đã trúng, không còn việc phải làm' };
  if (stage === 'Trượt thầu') return { text: 'Ghi lý do trượt để Radar nhắc ở gói sau' };
  const stuck = stuckOf({ bid: row.bid, stuck: row.stuck });
  const hub = { label: 'Mở AI Hub', to: hubLink(id) };
  if (stuck > 0) return { text: `Gỡ ${stuck} việc agent đang kẹt`, action: hub };
  if (stage === 'Chuẩn bị') return { text: 'Cho đội agent bắt đầu soạn hồ sơ', action: hub };
  const review = { label: 'Duyệt hồ sơ', to: `/bids/${id}/approve` };
  if (stage === 'Chờ phê duyệt') return { text: 'Duyệt các bản nháp đã soạn xong', action: review };
  if (stage === 'Chờ nộp')
    return {
      text: 'Nộp hồ sơ rồi đánh dấu đã nộp',
      action: { label: 'Nộp & kết quả', to: `/bids/${id}/result` },
    };
  const { done, total } = progressOf(row);
  return {
    text: `Soạn tiếp hồ sơ, đã duyệt ${done}/${total} mục`,
    action: hub,
  };
}
