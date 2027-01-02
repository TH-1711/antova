import { bidApi } from '@/lib/bids';
import { hubApi, stuckOf, type HubSummary } from '@/lib/hubs';

/** Một việc đang chờ người dùng, dùng cho chuông cảnh báo, dải AI Alert và TovaBot. */
export type InboxItem = { id: string; bidId: string; due: boolean; title: string; detail: string; to: string };

/** Việc của một gói đang soạn mà agent không tự làm tiếp được. */
function hubItem(hub: HubSummary): InboxItem | null {
  if (hub.bid.status !== 'PREPARING') return null;
  const parts = [
    [stuckOf(hub), 'việc đang kẹt'],
    [hub.tasks.NEEDS_ANSWER ?? 0, 'câu hỏi chờ bạn trả lời'],
    [hub.tasks.REVIEW ?? 0, 'bản nháp chờ bạn duyệt'],
  ] as const;
  const detail = parts.filter(([n]) => n > 0).map(([n, text]) => `${n} ${text}`);
  if (detail.length === 0) return null;
  const { id, tender } = hub.bid;
  const to = `/ai-hub/${id}?tab=tasks`;
  return { id: `hub-${id}`, bidId: id, due: false, title: tender.name, detail: detail.join(', '), to };
}

/** Hạn đóng thầu sắp tới và chỗ agent đang chờ người. `stuckHubs` là số Hub có việc chờ. */
export async function loadInbox(signal: AbortSignal) {
  const [reminders, hubs] = await Promise.all([bidApi.reminders(signal), hubApi.list(1, signal, 50)]);
  const deadlines: InboxItem[] = reminders.map((r) => ({
    id: `due-${r.bidId}`,
    bidId: r.bidId,
    due: true,
    title: r.tenderName,
    detail: `Còn không quá ${r.daysMark} ngày là đóng thầu`,
    to: `/bids/${r.bidId}`,
  }));
  const waiting = hubs.data.map(hubItem).filter((item) => item !== null);
  return { items: [...deadlines, ...waiting], stuckHubs: waiting.length };
}
