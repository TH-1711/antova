/** Tên icon của agent, khớp với components/Icon. */
type AgentIcon = 'pen' | 'users' | 'wrench';
import type { Draft, DraftKind } from '@/lib/aiHub';

export type Section = { kind: DraftKind; title: string; agent: string; icon: AgentIcon };

export const SECTIONS: readonly [Section, ...Section[]] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu', agent: 'Phòng Pháp chế', icon: 'pen' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm', agent: 'Kinh doanh, Tài chính, Nhân sự', icon: 'users' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật', agent: 'Kỹ thuật và các phòng liên quan', icon: 'wrench' },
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
  MISSING: 'Giao task ở AI Hub',
  PENDING: 'Xem tiến độ',
  WAITING: 'Duyệt bản nháp',
  REJECTED: 'Xem ghi chú',
  APPROVED: 'Xem tài liệu',
  FAILED: 'Xem lỗi',
};

/** Mỗi mục hồ sơ kèm trạng thái và các bản của nó. Nội dung đến từ kết quả task đã duyệt ở AI Hub. */
export const tasksOf = (drafts: readonly Draft[]) =>
  SECTIONS.map((section) => ({
    ...section,
    state: agentState(drafts, section.kind),
    runs: drafts.filter((d) => d.kind === section.kind),
  }));

export type Task = ReturnType<typeof tasksOf>[number];
