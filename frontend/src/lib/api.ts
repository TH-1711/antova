import { getSession, signOut, type Session, type User } from '@/lib/session';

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

/** inviteCode chỉ có với ADMIN. */
export type Me = User & { inviteCode: string | null };

export type Requirement = {
  id: string;
  name: string;
  condition: string;
  page: number;
  quote: string;
  severity: string;
  confirmed: boolean;
  edited: boolean;
  /** Giá trị AI trích ban đầu, null khi chưa sửa. */
  originalName: string | null;
  originalCondition: string | null;
  /** false: câu trích hoặc ngưỡng chưa được chứng minh. Giữ false cả khi người dùng đã sửa và xác nhận. */
  guardPassed: boolean;
  guardReason: string | null;
};

/** Phần chung của mọi lần chạy AI. aiMode là MOCK khi kết quả chỉ là dữ liệu mẫu. */
export type AiRun = {
  id: string;
  status: 'PENDING' | 'DONE' | 'FAILED';
  aiMode: 'MOCK' | 'API' | null;
  failureReason: string | null;
  createdAt: string;
};

export type ExtractionStep = 'QUEUED' | 'READING' | 'SAVING' | 'DONE' | 'FAILED';

export type DocumentChange = { label: string; page: number; status: 'ADDED' | 'CHANGED' | 'REMOVED' };

export type Extraction = AiRun & {
  tenderId: string;
  requirements: Requirement[];
  step: ExtractionStep;
  percent: number;
  /** Mục HSMT khác bản trích trước. null khi lần này đọc cả HSMT. */
  changes: DocumentChange[] | null;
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
    // FormData để trình duyệt tự đặt Content-Type kèm boundary.
    ...(body === undefined || body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  };
}

async function send(path: string, { method = 'GET', body, signal }: Options, token?: string): Promise<Response> {
  try {
    return await fetch('/api/v1' + path, {
      method,
      signal,
      headers: headersFor(body, token),
      body: body === undefined || body instanceof FormData ? body : JSON.stringify(body),
    });
  } catch (e) {
    if (signal?.aborted) throw e;
    throw new ApiError('network', 'Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.');
  }
}

/** Máy chủ hỏng có thể trả nội dung không phải JSON, khi đó dùng lời báo chung. */
async function toApiError(response: Response): Promise<ApiError> {
  const { error } = (await response.json().catch(() => ({}))) as ErrorBody;
  const fallback =
    response.status === 413
      ? 'File quá lớn so với giới hạn của máy chủ. Chọn file nhỏ hơn.'
      : 'Máy chủ chưa phản hồi được. Vui lòng thử lại.';
  return new ApiError(
    error?.code ?? 'unknown',
    error?.message ?? fallback,
    Object.fromEntries((error?.details ?? []).map((d) => [d.field, d.message])),
  );
}

/** Trả response thành công, lỗi thì ném ApiError. */
async function respond(path: string, options: Options): Promise<Response> {
  const token = getSession()?.token;
  const response = await send(path, options, token);
  if (response.ok) return response;

  const error = await toApiError(response);
  // Đọc mà máy chủ bảo yêu cầu sai thì hầu như là mã trên đường dẫn sai.
  if (response.status === 400 && error.code === 'bad_request' && (options.method ?? 'GET') === 'GET') {
    error.message = 'Không tìm thấy nội dung này. Kiểm tra lại đường dẫn.';
  }
  if (response.status === 401 && token) signOut();
  throw error;
}

/** Dùng trong lib/ để khai báo từng nhóm API. Screen gọi qua các hàm đã khai báo, không gọi thẳng. */
export async function request<T>(path: string, options: Options = {}): Promise<T> {
  const response = await respond(path, options);
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

/** Nội dung nhị phân, dùng để tải file về. */
export const requestBlob = (path: string) => respond(path, {}).then((r) => r.blob());

type Data<T> = { data: T };

/** Như request, nhưng bỏ vỏ {"data": ...}. */
export const requestData = <T>(path: string, options?: Options) => request<Data<T>>(path, options).then((r) => r.data);

export const api = {
  login: (body: { email: string; password: string }) =>
    request<Data<Session>>('/auth/login', { method: 'POST', body }).then((r) => r.data),
  register: (body: { fullName: string; email: string; password: string; companyName: string; inviteCode: string }) =>
    request<Data<Session>>('/auth/register', { method: 'POST', body }).then((r) => r.data),
  me: (signal: AbortSignal) => requestData<Me>('/auth/me', { signal }),
  tenders: (
    { q, category, page, perPage = 20 }: { q: string; category: string; page: number; perPage?: number },
    signal: AbortSignal,
  ) =>
    request<Page<Tender>>(
      '/tenders?' + new URLSearchParams({ q, category, page: String(page), perPage: String(perPage) }).toString(),
      { signal },
    ),
  tender: (id: string, signal: AbortSignal) =>
    request<Data<Tender>>(`/tenders/${encodeURIComponent(id)}`, { signal }).then((r) => r.data),
  extractions: (tenderId: string, signal: AbortSignal) =>
    request<Data<Extraction[]>>(`/tenders/${encodeURIComponent(tenderId)}/extractions`, { signal }).then((r) => r.data),
  requestExtraction: (tenderId: string) =>
    request<Data<Extraction>>(`/tenders/${encodeURIComponent(tenderId)}/extractions`, {
      method: 'POST',
    }).then((r) => r.data),
  /** Body rỗng là chỉ xác nhận, confirmed: false là bỏ xác nhận. */
  reviewRequirement: (id: string, body: { name?: string; condition?: string; confirmed?: boolean }) =>
    requestData<Requirement>(`/requirements/${encodeURIComponent(id)}`, { method: 'PATCH', body }),
};
