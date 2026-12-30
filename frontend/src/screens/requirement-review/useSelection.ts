import { useSearchParams } from 'react-router';
import type { Requirement } from '@/lib/api';

/** Yêu cầu đang xét nằm trên URL (?r=), chưa có thì lấy mục chưa xác nhận đầu tiên. Đã xác nhận hết mà chưa chọn yêu cầu nào thì xem tổng kết. */
export function useSelection(requirements: Requirement[]) {
  const [params, setParams] = useSearchParams();
  const wanted = params.get('r');
  const selected =
    requirements.find((r) => r.id === wanted) ?? requirements.find((r) => !r.confirmed) ?? requirements[0];
  const allConfirmed = requirements.length > 0 && requirements.every((r) => r.confirmed);
  const select = (id: string) => setParams({ r: id }, { replace: true });
  // Đánh dấu là vừa làm xong, để tổng kết nhận focus thay cho nút vừa bị gỡ.
  const showSummary = () => setParams({}, { state: 'finished' });

  /** Gọi sau khi xác nhận xong yêu cầu đang chọn: sang yêu cầu chưa xác nhận kế tiếp, hết thì tổng kết. */
  function advance() {
    const at = requirements.findIndex((r) => r.id === selected?.id);
    const rest = [...requirements.slice(at + 1), ...requirements.slice(0, at)];
    const next = rest.find((r) => !r.confirmed);
    if (next) select(next.id);
    else showSummary();
  }

  return { selected, allConfirmed, summary: allConfirmed && wanted === null, select, showSummary, advance };
}

export type Selection = ReturnType<typeof useSelection>;
