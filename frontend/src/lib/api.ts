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
};

export type Extraction = {
  id: string;
  tenderId: string;
  status: 'PENDING' | 'DONE' | 'FAILED';
  createdAt: string;
  requirements: Requirement[];
};

export class ApiError extends Error {
  readonly code: string;
  readonly fields: Record<string, string>;

  constructor(code: string, message: string, fields: Record<string, string> = {}) {
    super(message);
    this.code = code;
    this.fields = fields;
  }
}

type Options = { method?: 'GET' | 'POST'; body?: unknown; signal?: AbortSignal };
type ErrorBody = {
  error?: { code: string; message: string; details?: { field: string; message: string }[] };
};

async function request<T>(path: string, { method = 'GET', body, signal }: Options = {}): Promise<T> {
  const token = getSession()?.token;
  let response: Response;
  try {
    response = await fetch('/api/v1' + path, {
      method,
      signal,
      headers: {
        ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (e) {
    if (signal?.aborted) throw e;
    throw new ApiError('network', 'Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.');
  }
  if (response.ok) return (await response.json()) as T;

  const error = ((await response.json().catch(() => ({}))) as ErrorBody).error;
  if (response.status === 401 && token) signOut();
  throw new ApiError(
    error?.code ?? 'unknown',
    error?.message ?? 'Máy chủ chưa phản hồi được. Vui lòng thử lại.',
    Object.fromEntries((error?.details ?? []).map((d) => [d.field, d.message])),
  );
}

type Data<T> = { data: T };

export const api = {
  login: (body: { email: string; password: string }) =>
    request<Data<Session>>('/auth/login', { method: 'POST', body }).then((r) => r.data),
  register: (body: { fullName: string; email: string; password: string; companyName: string }) =>
    request<Data<Session>>('/auth/register', { method: 'POST', body }).then((r) => r.data),
  tenders: (query: { q: string; category: string; page: number }, signal: AbortSignal) =>
    request<Page<Tender>>(
      '/tenders?' + new URLSearchParams({ ...query, page: String(query.page) }).toString(),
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
};
