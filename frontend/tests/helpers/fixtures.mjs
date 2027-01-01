// Dữ liệu mẫu cho test M2-21. Đúng hình dạng Draft (lib/aiHub.ts) và BidFile (lib/dossiersApi.ts).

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

export const bidFile = (over = {}) => ({
  id: 'f1',
  fileName: 'Bảo lãnh dự thầu.pdf',
  contentType: 'application/pdf',
  sizeBytes: 1200,
  uploadedAt: '2027-01-01T09:00:00Z',
  ...over,
});

/** Kho khóa-giá trị trong bộ nhớ, thay cho localStorage. */
export function memoryStore() {
  const map = new Map();
  return {
    map,
    getItem: (key) => (map.has(key) ? map.get(key) : null),
    setItem: (key, value) => void map.set(key, String(value)),
  };
}

export const bytes = (text) => new TextEncoder().encode(text);
export const text = (data) => new TextDecoder().decode(data).replace(/\r\n/g, '\n');
