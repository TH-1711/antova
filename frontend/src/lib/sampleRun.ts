// Chuỗi bước của nút "Dùng dữ liệu mẫu". Chỉ import type, để Node nạp thẳng file này khi test.
// Bước nào cũng xem đã có chưa rồi mới ghi, nên bấm lại là làm tiếp và không ghi đè.
import type { FactInput } from '@/lib/capabilities';

export const SAMPLE_CODE = 'IB2500123582';

export const SAMPLE_FILE_NAMES: readonly string[] = [
  '1-don_du_thau.txt',
  '2-hop_dong_tuong_tu.txt',
  '3-dang_ky_doanh_nghiep.txt',
  '4-de_xuat_ky_thuat.txt',
];

export const SAMPLE_FACT = {
  kind: 'CONTRACT',
  name: '[Mẫu] Hợp đồng tương tự (dữ liệu giả)',
  field: 'contract.similar_value',
  value: 720_000_000,
  unit: 'VND',
} as const;

/** PDF một trang. Chỉ có chữ ASCII không ngoặc, nên vị trí trong chuỗi cũng là vị trí byte. */
function onePagePdf(lines: readonly string[]) {
  const text = lines.map((line, i) => `BT /F1 12 Tf 50 ${780 - i * 20} Td (${line}) Tj ET`).join('\n');
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>',
    `<< /Length ${text.length} >>\nstream\n${text}\nendstream`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  let body = '%PDF-1.4\n';
  let xref = `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  objects.forEach((object, i) => {
    xref += `${String(body.length).padStart(10, '0')} 00000 n \n`;
    body += `${i + 1} 0 obj\n${object}\nendobj\n`;
  });
  const trailer = `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${body.length}\n%%EOF\n`;
  return body + xref + trailer;
}

export const SAMPLE_EVIDENCE = {
  name: '[Mẫu] hop-dong-tuong-tu-du-lieu-gia.pdf',
  content: onePagePdf([
    'DU LIEU GIA de dung thu ANTOVA, khong co gia tri phap ly',
    'Mau hop dong tuong tu so 12/2025/HD-DEMO',
    'Gia tri hop dong: 720.000.000 VND',
  ]),
};

export const SAMPLE_STEPS = {
  tender: 'Tìm gói mẫu',
  document: 'Nạp HSMT mẫu',
  capability: 'Thêm chỉ số mẫu',
  extraction: 'Trích yêu cầu',
  bid: 'Tham gia gói mẫu',
  files: 'Tải file hồ sơ mẫu',
};

export type SampleStep = keyof typeof SAMPLE_STEPS;

export class SampleError extends Error {
  step: SampleStep;

  constructor(step: SampleStep, message: string) {
    super(message);
    this.step = step;
  }
}

/** hsmt đã có ký tự ngắt trang \f. */
export type SampleData = { hsmt: string; files: readonly { name: string; content: string }[] };

type Fact = {
  id: string;
  name: string;
  field: string;
  value: number | null;
  confirmed: boolean;
  evidence?: readonly unknown[];
};
type SampleBid = { id: string; dossierLocked: boolean; status?: string };

export type SampleDeps = {
  findTenders(q: string): Promise<readonly { id: string; code: string }[]>;
  documentPageCount(tenderId: string): Promise<number>;
  saveDocument(tenderId: string, content: string): Promise<unknown>;
  listFacts(): Promise<readonly Fact[]>;
  listEvidenceFiles(): Promise<readonly { id: string; fileName: string }[]>;
  uploadEvidence(name: string, content: string): Promise<{ id: string }>;
  createFact(input: FactInput): Promise<{ id: string }>;
  confirmFact(id: string): Promise<unknown>;
  listExtractions(tenderId: string): Promise<readonly { status: 'PENDING' | 'DONE' | 'FAILED' }[]>;
  requestExtraction(tenderId: string): Promise<unknown>;
  listBids(tenderId: string): Promise<readonly SampleBid[]>;
  createBid(tenderId: string): Promise<SampleBid>;
  /** Chuyển gói đã lưu sang đang soạn, như nút GO. */
  joinBid(bidId: string): Promise<unknown>;
  listBidFiles(bidId: string): Promise<readonly { fileName: string }[]>;
  uploadBidFile(bidId: string, name: string, content: string): Promise<unknown>;
};

async function findSampleTender(deps: SampleDeps) {
  const tender = (await deps.findTenders(SAMPLE_CODE)).find((t) => t.code === SAMPLE_CODE);
  if (tender) return tender.id;
  throw new Error(
    `Không thấy gói mẫu ${SAMPLE_CODE}. Có thể khẩu vị của công ty đang loại gói này, ` +
      'hoặc database chưa có gói demo.',
  );
}

async function loadDocument(deps: SampleDeps, tenderId: string, hsmt: string) {
  if ((await deps.documentPageCount(tenderId)) === 0) await deps.saveDocument(tenderId, hsmt);
}

async function createSampleFact(deps: SampleDeps) {
  const uploaded = (await deps.listEvidenceFiles()).find((f) => f.fileName === SAMPLE_EVIDENCE.name);
  const file = uploaded ?? (await deps.uploadEvidence(SAMPLE_EVIDENCE.name, SAMPLE_EVIDENCE.content));
  const { id } = await deps.createFact({
    ...SAMPLE_FACT,
    detail: 'Dữ liệu giả để dùng thử ANTOVA.',
    expiresOn: null,
    evidence: [{ fileId: file.id, page: 1 }],
    missingDocs: [],
  });
  await deps.confirmFact(id);
}

/** Chỉ số mẫu còn nguyên nhưng chưa xác nhận, do lần trước dừng giữa chừng. Đã sửa thì để người dùng tự xét. */
const isUnfinishedSample = (f: Fact) =>
  !f.confirmed &&
  f.name === SAMPLE_FACT.name &&
  f.field === SAMPLE_FACT.field &&
  f.value === SAMPLE_FACT.value &&
  f.evidence?.length !== 0;

/** Chỉ thêm khi công ty chưa có chỉ số nào, để số giả không lẫn vào năng lực thật. */
async function loadFact(deps: SampleDeps) {
  const facts = await deps.listFacts();
  if (facts.length === 0) return createSampleFact(deps);
  const unfinished = facts.find(isUnfinishedSample);
  if (unfinished) await deps.confirmFact(unfinished.id);
}

/** Lưu HSMT thì máy chủ tự trích. Chỉ gọi khi chưa có lần nào xong hoặc đang chạy. */
async function ensureExtraction(deps: SampleDeps, tenderId: string) {
  const runs = await deps.listExtractions(tenderId);
  if (runs.every((run) => run.status === 'FAILED')) await deps.requestExtraction(tenderId);
}

async function ensureBid(deps: SampleDeps, tenderId: string) {
  const [found] = await deps.listBids(tenderId);
  const bid = found ?? (await deps.createBid(tenderId));
  if (bid.status === 'SAVED') await deps.joinBid(bid.id);
  return bid;
}

/** Có file mà không file nào là file mẫu: công ty đang làm hồ sơ thật, không trộn file giả vào. */
const isOwnDossier = (files: readonly { fileName: string }[]) =>
  files.length > 0 && !files.some((f) => SAMPLE_FILE_NAMES.includes(f.fileName));

async function uploadMissing(deps: SampleDeps, bidId: string, files: SampleData['files']) {
  const current = await deps.listBidFiles(bidId);
  if (isOwnDossier(current)) return;
  const existing = new Set(current.map((f) => f.fileName));
  for (const file of files) {
    if (!existing.has(file.name)) await deps.uploadBidFile(bidId, file.name, file.content);
  }
}

async function inStep<T>(step: SampleStep, work: () => Promise<T>) {
  try {
    return await work();
  } catch (e) {
    const reason = e instanceof Error ? e.message : 'Có lỗi xảy ra.';
    throw new SampleError(step, `Dừng ở bước “${SAMPLE_STEPS[step]}”. ${reason}`);
  }
}

/** Không xác nhận yêu cầu nào: việc đó người dùng tự làm ở màn yêu cầu. */
export async function runSample(
  deps: SampleDeps,
  data: SampleData,
  user: { isAdmin: boolean },
  onStep: (step: SampleStep) => void = () => {},
) {
  const step = <T>(name: SampleStep, work: () => Promise<T>) => {
    onStep(name);
    return inStep(name, work);
  };
  const tenderId = await step('tender', () => findSampleTender(deps));
  await step('document', () => loadDocument(deps, tenderId, data.hsmt));
  if (user.isAdmin) await step('capability', () => loadFact(deps));
  await step('extraction', () => ensureExtraction(deps, tenderId));
  const bid = await step('bid', () => ensureBid(deps, tenderId));
  if (!bid.dossierLocked) await step('files', () => uploadMissing(deps, bid.id, data.files));
  return { tenderId };
}

/** Hiện khi chưa theo gói nào, hoặc hồ sơ mẫu chưa khóa, không phải hồ sơ thật, còn thiếu file. Đang tải thì ẩn. */
export function shouldShowGuide(
  bids: readonly { dossierLocked: boolean; tender: { code: string } }[],
  sampleBidFiles: readonly { fileName: string }[] | undefined,
) {
  if (bids.length === 0) return true;
  const sample = bids.find((b) => b.tender.code === SAMPLE_CODE);
  if (!sample || sample.dossierLocked || !sampleBidFiles || isOwnDossier(sampleBidFiles)) return false;
  return SAMPLE_FILE_NAMES.some((name) => !sampleBidFiles.some((f) => f.fileName === name));
}
