import type { RequirementField } from '@/lib/requirementFields';
import { getSession, signOut, type Session } from '@/lib/session';

export type Page<T> = {
  data: T[];
  meta: { page: number; perPage: number; total: number; totalPages: number };
};

export type Tender = {
  id: string;
  code: string;
  name: string;
  investor: string;
  category: string;
  province: string;
  estimatedPrice: number;
  closingAt: string;
};

export type Requirement = {
  id: string;
  name: string;
  condition: string;
  page: number;
  quote: string;
  severity: string;
  /** Loại yêu cầu, null khi chưa phân loại. */
  field: RequirementField | null;
  confirmed: boolean;
  edited: boolean;
  /** Giá trị AI trích ban đầu, null khi chưa sửa. originalField còn null khi AI không phân loại. */
  originalName: string | null;
  originalCondition: string | null;
  originalField: RequirementField | null;
};

/** Phần chung của mọi lần chạy AI. aiMode là MOCK khi kết quả chỉ là dữ liệu mẫu. */
export type AiRun = {
  id: string;
  status: 'PENDING' | 'DONE' | 'FAILED';
  aiMode: 'MOCK' | 'API' | null;
  failureReason: string | null;
  createdAt: string;
};

export type Extraction = AiRun & {
  tenderId: string;
  requirements: Requirement[];
};

/** Màn hình chỉ dùng lần trích xong mới nhất. Danh sách xếp mới nhất trước. */
export const latestDone = (list: readonly Extraction[]) => list.find((e) => e.status === 'DONE');

/** Lời báo khi lần trích bị lỗi, rỗng khi không lỗi. */
export function failureOf(run?: Extraction) {
  if (run?.status !== 'FAILED') return '';
  return run.failureReason ?? 'AI chưa trích được yêu cầu. Kiểm tra dịch vụ AI rồi chạy lại.';
}

export class ApiError extends Error {
  readonly code: string;
  readonly fields: Record<string, string>;

  constructor(code: string, message: string, fields: Record<string, string> = {}) {
    super(message);
    this.code = code;
    this.fields = fields;
  }
}

type Options = { method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'; body?: unknown; signal?: AbortSignal };
type ErrorBody = {
  error?: { code: string; message: string; details?: { field: string; message: string }[] };
};

function headersFor(body: unknown, token?: string): Record<string, string> {
  return {
    ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  };
}

async function send(path: string, { method = 'GET', body, signal }: Options, token?: string): Promise<Response> {
  try {
    return await fetch('/api/v1' + path, {
      method,
      signal,
      headers: headersFor(body, token),
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (e) {
    if (signal?.aborted) throw e;
    throw new ApiError('network', 'Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.');
  }
}

/** Máy chủ hỏng có thể trả nội dung không phải JSON, khi đó dùng lời báo chung. */
async function toApiError(response: Response): Promise<ApiError> {
  const { error } = (await response.json().catch(() => ({}))) as ErrorBody;
  return new ApiError(
    error?.code ?? 'unknown',
    error?.message ?? 'Máy chủ chưa phản hồi được. Vui lòng thử lại.',
    Object.fromEntries((error?.details ?? []).map((d) => [d.field, d.message])),
  );
}

/** Dùng trong lib/ để khai báo từng nhóm API. Screen gọi qua các hàm đã khai báo, không gọi thẳng. */
export async function request<T>(path: string, options: Options = {}): Promise<T> {
  const token = getSession()?.token;
  const response = await send(path, options, token);
  if (response.status === 204) return undefined as T;
  if (response.ok) return (await response.json()) as T;

  const error = await toApiError(response);
  if (response.status === 401 && token) signOut();
  throw error;
}

type Data<T> = { data: T };

/** Như request, nhưng bỏ vỏ {"data": ...}. */
export const requestData = <T>(path: string, options?: Options) =>
  request<Data<T>>(path, options).then((r) => r.data);

export const api = {
  login: (body: { email: string; password: string }) =>
    request<Data<Session>>('/auth/login', { method: 'POST', body }).then((r) => r.data),
  register: (body: { fullName: string; email: string; password: string; companyName: string }) =>
    request<Data<Session>>('/auth/register', { method: 'POST', body }).then((r) => r.data),
  tenders: (query: { q: string; category: string; page: number; perPage?: number }, signal: AbortSignal) =>
    request<Page<Tender>>(
      '/tenders?' +
        new URLSearchParams({
          q: query.q,
          category: query.category,
          page: String(query.page),
          ...(query.perPage ? { perPage: String(query.perPage) } : {}),
        }).toString(),
      { signal },
    ),
  tender: (id: string, signal: AbortSignal) =>
    request<Data<Tender>>(`/tenders/${encodeURIComponent(id)}`, { signal }).then((r) => r.data),
  extractions: (tenderId: string, signal: AbortSignal) =>
    request<Data<Extraction[]>>(`/tenders/${encodeURIComponent(tenderId)}/extractions`, { signal }).then(
      (r) => r.data,
    ),
  requestExtraction: (tenderId: string) =>
    request<Data<Extraction>>(`/tenders/${encodeURIComponent(tenderId)}/extractions`, {
      method: 'POST',
    }).then((r) => r.data),
  /** Body rỗng là chỉ xác nhận, confirmed: false là bỏ xác nhận, field rỗng là bỏ phân loại. */
  reviewRequirement: (id: string, body: { name?: string; condition?: string; field?: string; confirmed?: boolean }) =>
    requestData<Requirement>(`/requirements/${encodeURIComponent(id)}`, { method: 'PATCH', body }),
};
