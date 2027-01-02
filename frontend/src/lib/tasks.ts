import { requestBlob, requestData } from '@/lib/api';

export type TaskStatus =
  | 'PROPOSED'
  | 'QUEUED'
  | 'RUNNING'
  | 'NEEDS_ANSWER'
  | 'REVIEW'
  | 'DONE'
  | 'BLOCKED'
  | 'FAILED'
  | 'OBSOLETE';

export const TASK_STATES = {
  PROPOSED: { label: 'Chờ duyệt gửi', tone: 'info', icon: 'send' },
  QUEUED: { label: 'Chờ chạy', tone: 'neutral', icon: 'clock' },
  RUNNING: { label: 'Đang làm', tone: 'info', icon: 'pen' },
  NEEDS_ANSWER: { label: 'Chờ trả lời', tone: 'warning', icon: 'message' },
  REVIEW: { label: 'Chờ duyệt', tone: 'warning', icon: 'help' },
  DONE: { label: 'Đã đóng', tone: 'success', icon: 'check' },
  BLOCKED: { label: 'Đang kẹt', tone: 'danger', icon: 'x' },
  FAILED: { label: 'Lỗi', tone: 'danger', icon: 'alert' },
  OBSOLETE: { label: 'Đã bỏ', tone: 'neutral', icon: 'trash' },
} as const;

export type WorkPackage = {
  checklist: { text: string; done: boolean; page: number | null }[];
  citations: { page: number; quote: string }[];
  missing: { question: string; page: number | null }[];
  notes: string[];
};

export type TaskMessage = {
  id: string;
  authorName: string;
  kind: string;
  body: string;
  fileId: string | null;
  createdAt: string;
};

export type TaskRun = {
  seq: number;
  byAi: boolean;
  author: string;
  factsVersion: number;
  result: string;
  createdAt: string;
};

export type Task = {
  id: string;
  bidId: string;
  departmentId: string;
  /** null là Bid Manager giao. */
  assignerDepartmentId: string | null;
  parentId: string | null;
  title: string;
  detail: string;
  actionCode: string | null;
  deadline: string | null;
  status: TaskStatus;
  result: string | null;
  workPackage: WorkPackage | null;
  aiMode: 'MOCK' | 'API' | null;
  failureReason: string | null;
  createdAt: string;
  canApprove: boolean;
  canWork: boolean;
  /** Lần chạy gần nhất dùng bảng số liệu cũ. */
  outdated: boolean;
  dossierItemId: string | null;
  noDossier: boolean;
  /** Chỉ có khi xem một task. */
  messages: TaskMessage[];
};

export type NewTask = {
  bidId: string;
  departmentId: string;
  parentId: string | null;
  title: string;
  detail: string;
  deadline: string | null;
};

export type Decision = 'APPROVE' | 'RETURN' | 'REJECT';

const path = (id: string, action = '') => `/tasks/${encodeURIComponent(id)}${action}`;
const post = (url: string, body?: unknown) => requestData<Task>(url, { method: 'POST', body });

export const taskApi = {
  list: (bidId: string, signal: AbortSignal) =>
    requestData<Task[]>(`/tasks?bidId=${encodeURIComponent(bidId)}`, { signal }),
  get: (id: string, signal: AbortSignal) => requestData<Task>(path(id), { signal }),
  create: (body: NewTask) => post('/tasks', body),
  /** AI Manager đề xuất từ yêu cầu HSMT, trả về các task mới. */
  plan: (bidId: string) => requestData<Task[]>('/tasks/proposals', { method: 'POST', body: { bidId } }),
  dispatch: (id: string) => post(path(id, '/dispatches')),
  review: (id: string, decision: Decision, comment: string) => post(path(id, '/reviews'), { decision, comment }),
  message: (id: string, content: string) => post(path(id, '/messages'), { content }),
  submit: (id: string, content: string) => post(path(id, '/results'), { content }),
  cancel: (id: string) => post(path(id, '/cancellations')),
  chooseItem: (id: string, body: { dossierItemId: string | null; none: boolean }) =>
    requestData<Task>(path(id, ''), { method: 'PATCH', body }),
  rerun: (id: string) => post(path(id, '/runs')),
  runs: (id: string, signal: AbortSignal) => requestData<TaskRun[]>(path(id, '/runs'), { signal }),
  /** Form có "content" và "file". */
  answer: (id: string, form: FormData) => post(path(id, '/answers'), form),
  file: (id: string, fileId: string) => requestBlob(path(id, `/files/${encodeURIComponent(fileId)}`)),
};
