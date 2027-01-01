/** Tên icon của agent, khớp với components/Icon. */
type AgentIcon = 'pen' | 'users' | 'wrench';
import type { Draft, DraftKind } from '@/lib/aiHub';

export type Section = { kind: DraftKind; title: string; agent: string; icon: AgentIcon };

export const SECTIONS: readonly [Section, ...Section[]] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu', agent: 'AI Pháp chế', icon: 'pen' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm', agent: 'AI Nhân sự và Tài chính', icon: 'users' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật', agent: 'AI Kỹ thuật', icon: 'wrench' },
];

export const AGENT_STATES = {
  MISSING: { label: 'Chưa bắt đầu', tone: 'neutral', icon: 'clock' },
  PENDING: { label: 'Đang xử lý', tone: 'info', icon: 'bot' },
  WAITING: { label: 'Chờ phê duyệt', tone: 'warning', icon: 'help' },
  REJECTED: { label: 'Cần chỉnh sửa', tone: 'danger', icon: 'x' },
  APPROVED: { label: 'Đã phê duyệt', tone: 'success', icon: 'check' },
  FAILED: { label: 'Thất bại', tone: 'danger', icon: 'alert' },
} as const;

export type AgentState = keyof typeof AGENT_STATES;

/** Trạng thái của một mục. Danh sách bản nháp xếp mới nhất ở trên. */
export function agentState(drafts: readonly Draft[], kind: DraftKind): AgentState {
  const mine = drafts.filter((d) => d.kind === kind);
  const latest = mine[0];
  if (latest?.status === 'PENDING') return 'PENDING';
  if (latest?.status === 'FAILED') return 'FAILED';
  return mine.find((d) => d.status === 'DONE')?.review ?? 'MISSING';
}

/** Việc người dùng làm tiếp với một mục, theo trạng thái. */
export const AGENT_ACTIONS: Record<AgentState, string> = {
  MISSING: 'Soạn mục này',
  PENDING: 'Xem tiến độ',
  WAITING: 'Duyệt bản nháp',
  REJECTED: 'Xem và sửa',
  APPROVED: 'Xem tài liệu',
  FAILED: 'Chạy lại',
};

/** Mỗi mục là một nhiệm vụ của một agent, kèm trạng thái và các lần chạy của nó. */
export const tasksOf = (drafts: readonly Draft[]) =>
  SECTIONS.map((section) => ({
    ...section,
    state: agentState(drafts, section.kind),
    runs: drafts.filter((d) => d.kind === section.kind),
  }));

export type Task = ReturnType<typeof tasksOf>[number];

export const HUB_STATES = {
  FAILED: { label: 'Có mục lỗi', tone: 'danger', action: 'Chạy lại' },
  REJECTED: { label: 'Cần chỉnh sửa', tone: 'danger', action: 'Xem và sửa' },
  PENDING: { label: 'Đang xử lý', tone: 'info', action: 'Xem tiến độ' },
  WAITING: { label: 'Chờ phê duyệt', tone: 'warning', action: 'Duyệt bản nháp' },
  PARTIAL: { label: 'Còn mục chưa soạn', tone: 'neutral', action: 'Soạn tiếp' },
  MISSING: { label: 'Chưa bắt đầu', tone: 'neutral', action: 'Bắt đầu soạn' },
  APPROVED: { label: 'Đã phê duyệt đủ', tone: 'success', action: 'Mở hồ sơ' },
} as const;

export type HubState = keyof typeof HUB_STATES;

/** Trạng thái chung của Hub: việc cần người xử lý gấp nhất đứng trước. */
export function hubState(drafts: readonly Draft[]): HubState {
  const states = SECTIONS.map((s) => agentState(drafts, s.kind));
  const urgent = (['FAILED', 'REJECTED', 'PENDING', 'WAITING'] as const).find((s) => states.includes(s));
  if (urgent) return urgent;
  if (states.every((s) => s === 'APPROVED')) return 'APPROVED';
  return states.every((s) => s === 'MISSING') ? 'MISSING' : 'PARTIAL';
}
