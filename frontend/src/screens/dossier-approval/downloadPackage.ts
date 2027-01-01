import { aiHubApi, type Draft } from '@/lib/aiHub';
import { DRAFT_SECTIONS, latestReady } from '@/lib/approvalRules';
import { approvalsApi } from '@/lib/approvals';
import { bidApi } from '@/lib/bids';
import { dossiersApi, type BidFile } from '@/lib/dossiersApi';
import { packageEntries, packageName } from '@/lib/packageFiles';
import { saveBlob } from '@/lib/saveBlob';
import { zipStore } from '@/lib/zip';
import { lockGate } from './gates';

/** Đọc lại mọi thứ ngay trước khi tải, vì tài liệu có thể đã đổi ở tab khác. */
async function fetchDossier(bidId: string) {
  const { signal } = new AbortController();
  const [bid, drafts, files] = await Promise.all([
    bidApi.get(bidId, signal),
    aiHubApi.drafts(bidId, signal),
    dossiersApi.files(bidId, signal),
  ]);
  return { bid, drafts, files };
}

/** Gói chưa nộp thì lượt khóa trên trình duyệt phải còn hiệu lực. Gói đã nộp không cần tới điểm. */
async function requireLock(bidId: string, drafts: Draft[], files: BidFile[]) {
  const { signal } = new AbortController();
  const [score, approvals] = await Promise.all([
    dossiersApi.savedScore(bidId, signal),
    approvalsApi.list(bidId),
  ]);
  if (!lockGate({ drafts, files, score, approvals, dossierLocked: false }).download) {
    throw new Error('Tài liệu đã đổi nên lượt khóa hết hiệu lực. Xem lại rồi khóa lại.');
  }
}

async function attachment(bidId: string, { id, fileName }: BidFile) {
  try {
    const blob = await dossiersApi.content(bidId, id);
    return { fileName, data: new Uint8Array(await blob.arrayBuffer()) };
  } catch (cause) {
    const reason = cause instanceof Error ? cause.message : '';
    throw new Error(`Chưa tạo bộ hồ sơ vì không tải được file “${fileName}”. ${reason}`, { cause });
  }
}

const sectionsOf = (drafts: readonly Draft[]) =>
  DRAFT_SECTIONS.flatMap(({ kind, title }) => {
    const draft = latestReady(drafts, kind);
    return draft ? [{ ...draft, title, content: draft.content ?? '' }] : [];
  });

/** Tạo zip trong trình duyệt rồi tải về. Thiếu một file thì không tạo. */
export async function downloadPackage(bidId: string) {
  const dossier = await fetchDossier(bidId);
  const { tender, dossierLocked } = dossier.bid;
  if (!dossierLocked) await requireLock(bidId, dossier.drafts, dossier.files);
  const files = [];
  // Lần lượt từng file, để không dồn nhiều lượt tải lớn cùng lúc.
  for (const file of dossier.files) files.push(await attachment(bidId, file));
  const entries = packageEntries({ tender, drafts: sectionsOf(dossier.drafts), files, trial: !dossierLocked });
  saveBlob(new Blob([zipStore(entries)], { type: 'application/zip' }), packageName(tender.code));
}
