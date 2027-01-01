// Nội dung của bộ hồ sơ tải về: bản nháp, file đính kèm và mục lục.
// Chỉ import type, để Node nạp thẳng file này khi test.

type Review = 'WAITING' | 'APPROVED' | 'REJECTED';
type PackageDraft = {
  title: string;
  content: string;
  aiMode: 'MOCK' | 'API' | null;
  citations: readonly { page: number; quote: string }[];
  review: Review;
};

export type PackageInput = {
  tender: { code: string; name: string };
  drafts: readonly PackageDraft[];
  files: readonly { fileName: string; data: Uint8Array }[];
  /** true khi máy chủ chưa khóa hồ sơ. */
  trial: boolean;
};

const REVIEW_LABELS: Record<Review, string> = { WAITING: 'chờ duyệt', APPROVED: 'đã duyệt', REJECTED: 'cần sửa' };

/** Bỏ ký tự cấm của Windows (gồm / và \), ký tự điều khiển, ".." và dấu chấm, khoảng trắng ở cuối. */
const safeName = (name: string) =>
  name
    .replace(/[\\/<>:"|?*\p{Cc}\p{Bidi_Control}]/gu, '')
    .replaceAll('..', '')
    .replace(/[. ]+$/, '');

/** Tên Windows dành riêng cho thiết bị, kể cả khi có đuôi. */
const RESERVED = /^(con|prn|aux|nul|com[1-9¹²³]|lpt[1-9¹²³]) *(\.|$)/i;

function attachmentName(fileName: string) {
  const name = safeName(fileName) || 'tep-khong-ten';
  return RESERVED.test(name) ? `_${name}` : name;
}

/** Trả hàm đặt tên không trùng, không phân biệt hoa thường: thêm " (2)", " (3)" trước đuôi. */
function uniqueNames() {
  const used = new Set<string>();
  return (name: string) => {
    const dot = name.lastIndexOf('.');
    const cut = dot > 0 ? dot : name.length;
    let candidate = name;
    for (let n = 2; used.has(candidate.toLowerCase()); n += 1) {
      candidate = `${name.slice(0, cut)} (${n})${name.slice(cut)}`;
    }
    used.add(candidate.toLowerCase());
    return candidate;
  };
}

function draftText({ content, aiMode, citations }: PackageDraft) {
  const label = aiMode === 'MOCK' ? 'AI soạn (dữ liệu mẫu)' : 'AI soạn';
  const sources = citations.map((c) => `Trang ${c.page}: ${c.quote}`);
  const basis = sources.length > 0 ? ['', 'Căn cứ trong HSMT:', ...sources] : [];
  return [label, '', content, ...basis, ''].join('\n');
}

function indexText({ tender, drafts, trial }: PackageInput, fileNames: readonly string[]) {
  const sections = drafts.map((d, i) => `${i + 1}. ${d.title}: ${REVIEW_LABELS[d.review]}`);
  const attached = fileNames.map((name) => `- ${name}`);
  return [
    'Bộ hồ sơ dự thầu',
    `Mã gói: ${tender.code}`,
    `Tên gói: ${tender.name}`,
    ...(trial ? ['Bản duyệt thử: máy chủ chưa ghi nhận lượt duyệt.'] : []),
    '',
    'Bản nháp:',
    ...(sections.length > 0 ? sections : ['Không có bản nháp.']),
    '',
    'File đính kèm:',
    ...(attached.length > 0 ? attached : ['Không có file.']),
    '',
  ].join('\n');
}

export function packageEntries(input: PackageInput): { name: string; data: Uint8Array }[] {
  const encoder = new TextEncoder();
  const unique = uniqueNames();
  const drafts = input.drafts.map((draft, i) => ({
    name: `ban-nhap/${i + 1}-${safeName(draft.title)}.txt`,
    data: encoder.encode(draftText(draft)),
  }));
  const files = input.files.map((file) => ({
    fileName: unique(attachmentName(file.fileName)),
    data: file.data,
  }));
  const index = indexText(input, files.map((f) => f.fileName));
  return [
    ...drafts,
    ...files.map((f) => ({ name: `tep-dinh-kem/${f.fileName}`, data: f.data })),
    { name: 'muc-luc.txt', data: encoder.encode(index) },
  ];
}

export const packageName = (tenderCode: string) => `ho-so-${safeName(tenderCode) || 'goi-thau'}.zip`;
