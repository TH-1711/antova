import { hubApi } from '@/lib/hubs';
import { taskApi } from '@/lib/tasks';
import { useQuery } from '@/lib/useQuery';
import { isWorking } from './deskState';

/** Đội của gói và task của nó, hỏi lại khi còn agent đang chạy. */
export function useOffice(bidId: string) {
  return useQuery(
    `office:${bidId}`,
    async (signal) => {
      const [hub, tasks] = await Promise.all([hubApi.get(bidId, signal), taskApi.list(bidId, signal)]);
      const agents = hub.members.map((m) => m.agent);
      // Gói chưa có Hub thì phòng nào cũng nhận được task.
      const team = hub.members.filter((m) => !hub.created || m.inTeam).map((m) => m.agent);
      return { agents, team, tasks };
    },
    ({ agents, tasks }) => isWorking(tasks, agents),
  );
}
