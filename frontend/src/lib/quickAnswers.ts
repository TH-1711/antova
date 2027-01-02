import { daysLeft } from '@/lib/format';
import { loadInbox } from '@/lib/inbox';
import { awaitingDecision, companyBids } from '@/lib/opportunities';
import { riskApi } from '@/lib/risks';

export type QuickAnswer = { intro: string; links: { to: string; text: string; note: string }[] };

async function todo(signal: AbortSignal): Promise<QuickAnswer> {
  const { items } = await loadInbox(signal);
  return {
    intro: items.length > 0 ? `Có ${items.length} việc đang chờ bạn.` : 'Chưa có việc nào cần bạn xử lý.',
    links: items.map((i) => ({ to: i.to, text: i.title, note: i.detail })),
  };
}

/** Chưa có gợi ý tham gia tự động, nên chỉ liệt kê gói còn chờ quyết định để người dùng tự xem. */
async function decide(signal: AbortSignal): Promise<QuickAnswer> {
  const waiting = awaitingDecision(await companyBids(signal));
  return {
    intro:
      waiting.length > 0
        ? `Chưa có gợi ý tự động. Đây là ${waiting.length} gói bạn đang tìm hiểu, chưa quyết định:`
        : 'Không có gói nào đang chờ quyết định.',
    links: waiting.map(({ tender }) => ({
      to: `/tenders/${tender.id}/assessment`,
      text: tender.name,
      note: daysLeft(tender.closingAt),
    })),
  };
}

async function risks(signal: AbortSignal): Promise<QuickAnswer> {
  const preparing = (await companyBids(signal)).filter((b) => b.status === 'PREPARING');
  const links = await Promise.all(
    preparing.map(async (bid) => {
      const done = (await riskApi.scans(bid.id, signal)).find((s) => s.status === 'DONE');
      const note = done ? `${done.warnings.length} cảnh báo ở lần quét gần nhất` : 'Chưa quét';
      return { to: `/risk-radar?bid=${bid.id}`, text: bid.tender.name, note };
    }),
  );
  return { intro: links.length > 0 ? 'Rủi ro của các gói đang soạn:' : 'Chưa có gói nào đang soạn.', links };
}

export const QUICK = [
  { key: 'todo', label: 'Việc cần làm hôm nay', icon: 'list', load: todo },
  { key: 'decide', label: 'Gói nào nên tham dự?', icon: 'clock', load: decide },
  { key: 'risk', label: 'Cảnh báo rủi ro', icon: 'radar', load: risks },
] as const;

export type QuickKey = (typeof QUICK)[number]['key'];
