import { agentApi } from '@/lib/agentApi';
import { taskApi } from '@/lib/tasks';
import { useQuery } from '@/lib/useQuery';
import { isWorking } from './deskState';

/** Agent của các phòng và task của gói đang chọn, hỏi lại khi còn agent đang chạy. */
export function useOffice(bidId: string) {
  return useQuery(
    `office:${bidId}`,
    async (signal) => {
      const [agents, tasks] = await Promise.all([agentApi.list(signal), taskApi.list(bidId, signal)]);
      return { agents, tasks };
    },
    ({ agents, tasks }) => isWorking(tasks, agents),
  );
}
