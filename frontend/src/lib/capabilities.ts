import { request, requestBlob, requestData } from '@/lib/api';

export type CapabilityKind = 'PRODUCT' | 'PERSONNEL' | 'FINANCE' | 'CONTRACT' | 'DOCUMENT';

export type CapabilityInput = {
  name: string;
  detail: string;
  amount: number | null;
  /** Ngày không có giờ, dạng 2027-01-31. */
  expiresOn: string | null;
};

export type Capability = CapabilityInput & { id: string; kind: CapabilityKind };

export const capabilityApi = {
  list: (kind: CapabilityKind, signal: AbortSignal) =>
    requestData<Capability[]>(`/capabilities?kind=${kind}`, { signal }),
  create: (kind: CapabilityKind, body: CapabilityInput) =>
    requestData<Capability>(`/capabilities?kind=${kind}`, { method: 'POST', body }),
  update: (id: string, body: CapabilityInput) =>
    requestData<Capability>(`/capabilities/${id}`, { method: 'PUT', body }),
  remove: (id: string) => request<void>(`/capabilities/${id}`, { method: 'DELETE' }),
};

/**
 * Chỉ số bộ chấm so được. field phải trùng giá trị trong ai-service/app/rules/fields.yaml,
 * unit phải là chữ mà UNIT_ALIASES trong ai-service/app/service/scoring.py hiểu.
 * TODO: chép tay, fields.yaml đổi thì sửa theo. Chưa có API trả danh sách này.
 */
export const METRICS = [
  { field: 'contract.similar_value', label: 'Giá trị hợp đồng tương tự', kind: 'CONTRACT', unit: 'VND',
    hint: 'Mỗi hợp đồng ghi một chỉ số. Một hợp đồng đủ lớn là đạt.' },
  { field: 'contract.similar_count', label: 'Số hợp đồng tương tự', kind: 'CONTRACT', unit: 'hợp đồng',
    hint: 'Chỉ giữ một con số tổng. Nhiều số khác nhau có thể thành “chưa rõ”.' },
  { field: 'finance.avg_revenue', label: 'Doanh thu bình quân năm', kind: 'FINANCE', unit: 'VND',
    hint: 'Chỉ giữ một con số. Nhiều số khác nhau có thể thành “chưa rõ”.' },
  { field: 'finance.net_worth', label: 'Giá trị tài sản ròng', kind: 'FINANCE', unit: 'VND',
    hint: 'Chỉ giữ một con số. Nhiều số khác nhau có thể thành “chưa rõ”.' },
  { field: 'personnel.key_count', label: 'Số nhân sự chủ chốt', kind: 'PERSONNEL', unit: 'người',
    hint: 'Chỉ giữ một con số tổng. Nhiều số khác nhau có thể thành “chưa rõ”.' },
] as const satisfies readonly {
  field: string;
  label: string;
  kind: CapabilityKind;
  unit: 'VND' | 'hợp đồng' | 'người';
  hint: string;
}[];

export type Metric = (typeof METRICS)[number];

export const metricOf = (field: string) => METRICS.find((m) => m.field === field);

export type CapabilityFile = {
  id: string;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  uploadedAt: string;
};

export type Evidence = { fileId: string; page: number };

export type FactInput = {
  kind: CapabilityKind;
  name: string;
  detail: string;
  field: string;
  value: number;
  unit: string | null;
  expiresOn: string | null;
  evidence: Evidence[];
  missingDocs: string[];
};

export type Fact = Omit<FactInput, 'value' | 'evidence'> & {
  id: string;
  value: number | null;
  evidence: (Evidence & { file: string })[];
  confirmed: boolean;
  confirmedAt: string | null;
};

/** Chỉ số AI đề xuất từ một file. Chưa lưu gì cho tới khi người dùng bấm lưu. */
export type Proposal = {
  field: string;
  name: string;
  value: number;
  unit: string;
  page: number;
  quote: string;
  /** Đọc từ trang scan, con số cần nhìn lại. */
  scanned: boolean;
};

export type FileExtraction = {
  aiMode: 'MOCK' | 'API';
  facts: Proposal[];
  /** Số đề xuất bị loại vì không khớp giấy tờ. */
  dropped: number;
  unreadPages: number[];
};

export const fileApi = {
  /** Chỉ file PDF. Tốn tiền khi AI chạy thật, nên chỉ gọi khi người dùng bấm. */
  extract: (id: string) =>
    requestData<FileExtraction>(`/capabilities/files/${id}/extractions`, { method: 'POST' }),
  list: (signal: AbortSignal) => requestData<CapabilityFile[]>('/capabilities/files', { signal }),
  /** Form có đúng một trường "file". */
  upload: (form: FormData) => requestData<CapabilityFile>('/capabilities/files', { method: 'POST', body: form }),
  content: (id: string) => requestBlob(`/capabilities/files/${id}/content`),
  remove: (id: string) => request<void>(`/capabilities/files/${id}`, { method: 'DELETE' }),
};

export const factApi = {
  list: (signal: AbortSignal) => requestData<Fact[]>('/capabilities/facts', { signal }),
  create: (body: FactInput) => requestData<Fact>('/capabilities/facts', { method: 'POST', body }),
  /** Thay toàn bộ và làm mất xác nhận. */
  replace: (id: string, body: FactInput) =>
    requestData<Fact>(`/capabilities/facts/${id}`, { method: 'PUT', body }),
  confirm: (id: string) => requestData<Fact>(`/capabilities/facts/${id}/confirmation`, { method: 'POST' }),
};
