// Dữ liệu mẫu cho test M2-21. Đúng hình dạng Draft (lib/aiHub.ts), Approval và DossierLock (lib/approvalsApi.ts).

export const KINDS = ['COVER_LETTER', 'CAPABILITY', 'TECHNICAL'];

export const draft = (over = {}) => ({
  id: 'd1',
  bidId: 'bid-1',
  kind: 'COVER_LETTER',
  status: 'DONE',
  aiMode: 'API',
  failureReason: null,
  createdAt: '2027-01-01T08:00:00Z',
  content: 'Nội dung bản nháp',
  citations: [{ page: 3, quote: 'Nhà thầu nộp đơn dự thầu theo mẫu' }],
  review: 'APPROVED',
  reviewNote: null,
  ...over,
});

/** Ba mục đều có bản nháp xong và đã duyệt. */
export const approvedDrafts = () => KINDS.map((kind, i) => draft({ id: `d${i + 1}`, kind }));

/** Mặc định là lượt duyệt cổng 2 còn hiệu lực. */
export const approval = (over = {}) => ({
  id: 'ap1',
  bidId: 'bid-1',
  gate: 2,
  draftId: null,
  approvedBy: 'u1',
  approvedAt: '2027-01-01T10:00:00Z',
  valid: true,
  ...over,
});

/** Một lượt duyệt cổng 3 còn hiệu lực cho mỗi bản nháp. */
export const draftApprovals = (drafts) =>
  drafts.map((d) => approval({ id: `ap-${d.id}`, gate: 3, draftId: d.id }));

/** Mặc định là lần khóa đang mở hiệu lực, nên ba trường mở khóa là null. */
export const dossierLock = (over = {}) => ({
  id: 'l1',
  bidId: 'bid-1',
  version: 1,
  lockedBy: 'u1',
  lockedAt: '2027-01-01T11:00:00Z',
  manifest: '{}',
  unlockedBy: null,
  unlockedAt: null,
  unlockReason: null,
  ...over,
});
