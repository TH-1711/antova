import { LinkButton } from '@/components/LinkButton';
import { NextStepBar } from '@/components/NextStepBar';
import type { Bid } from '@/lib/bids';
import { hubLink } from '@/lib/hubs';
import type { NextStep } from '@/lib/nextStep';
import type { Task } from '@/lib/tasks';
import { waitingOn } from './deskState';
import { useOffice } from './useOffice';

function nextOf(bidId: string, tasks: readonly Task[]): NextStep {
  const live = tasks.filter((t) => t.status !== 'OBSOLETE');
  const waiting = waitingOn(live).length;
  const open = { label: 'Mở công việc', to: hubLink(bidId, { tab: 'tasks' }) };
  if (waiting > 0) return { text: `Xử lý ${waiting} việc đang chờ bạn trong Hub`, action: open };
  if (live.length === 0) return { text: 'Giao việc đầu tiên cho đội agent', action: open };
  if (live.some((t) => t.status !== 'DONE')) return { text: 'Đội agent đang làm, chờ kết quả', action: open };
  return { text: 'Duyệt bộ hồ sơ đã soạn', action: { label: 'Duyệt hồ sơ', to: `/bids/${bidId}/approve` } };
}

export function HubNext({ bid }: { bid: Bid }) {
  const { data } = useOffice(bid.id);
  if (!data) return null;
  return (
    <NextStepBar {...nextOf(bid.id, data.tasks)}>
      <LinkButton to={`/risk-radar?bid=${bid.id}`}>Radar Rủi Ro</LinkButton>
      <LinkButton to="/ai-hub/ask">Hỏi phòng ban</LinkButton>
    </NextStepBar>
  );
}
