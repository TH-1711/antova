import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import { tasksOf } from '@/lib/agents';

/** Gói đã quyết định tham gia và các bản nháp của nó. */
export type Execution = { bid: Bid; drafts: Draft[] };

export const STAGE_NAMES = [
  'Chuẩn bị',
  'Soạn hồ sơ',
  'Chờ phê duyệt',
  'Chờ nộp',
  'Chờ kết quả',
  'Trúng thầu',
  'Trượt thầu',
] as const;

type Stage = { name: (typeof STAGE_NAMES)[number]; tone: 'neutral' | 'info' | 'warning' | 'success' | 'danger' };

const RESULTS: Partial<Record<Bid['status'], Stage>> = {
  SUBMITTED: { name: 'Chờ kết quả', tone: 'warning' },
  WON: { name: 'Trúng thầu', tone: 'success' },
  LOST: { name: 'Trượt thầu', tone: 'danger' },
};

/** Giai đoạn suy ra từ trạng thái gói và các bản nháp, không ai đặt tay. */
export function stageOf({ bid, drafts }: Execution): Stage {
  const result = RESULTS[bid.status];
  if (result) return result;
  const states = tasksOf(drafts).map((t) => t.state);
  if (states.every((s) => s === 'MISSING')) return { name: 'Chuẩn bị', tone: 'neutral' };
  if (states.every((s) => s === 'APPROVED')) return { name: 'Chờ nộp', tone: 'success' };
  if (states.every((s) => s === 'APPROVED' || s === 'WAITING')) return { name: 'Chờ phê duyệt', tone: 'warning' };
  return { name: 'Soạn hồ sơ', tone: 'info' };
}

export function progressOf({ drafts }: Execution) {
  const tasks = tasksOf(drafts);
  return { done: tasks.filter((t) => t.state === 'APPROVED').length, total: tasks.length };
}

/** Việc chặn: mục soạn lỗi hoặc bị yêu cầu sửa, chỉ tính khi còn đang soạn. */
export const blockersOf = ({ bid, drafts }: Execution) =>
  bid.status === 'PREPARING' ? tasksOf(drafts).filter((t) => t.state === 'REJECTED' || t.state === 'FAILED') : [];
