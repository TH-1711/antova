import { Alert } from '@/components/Alert';
import { dossierItemApi } from '@/lib/dossierItems';
import { taskApi, type Task } from '@/lib/tasks';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

/** Kết quả task vào mục hồ sơ nào. Gói không có danh mục và task con thì không hiện. */
export function ItemPicker({ task, onChanged }: { task: Task; onChanged: () => void }) {
  const items = useQuery(`picker:${task.bidId}`, (signal) => dossierItemApi.list(task.bidId, signal));
  const { pending, error, run } = useAction();
  const own = task.parentId === null && task.assignerDepartmentId === null;
  const choices = items.data?.filter((i) => i.removedReason === null && i.draftKind) ?? [];
  if (!own || choices.length === 0) return null;

  const choose = (value: string) =>
    void run(async () => {
      const none = value === 'none';
      await taskApi.chooseItem(task.id, { dossierItemId: none || !value ? null : value, none });
      onChanged();
    });

  return (
    <div className="grid gap-1.5">
      <label className="grid gap-1.5 text-sm font-semibold">
        Mục hồ sơ của task
        <select
          className="border-line rounded-control bg-surface min-h-11 border px-3 font-normal"
          value={task.noDossier ? 'none' : (task.dossierItemId ?? '')}
          disabled={pending}
          onChange={(e) => choose(e.target.value)}
        >
          <option value="">Chưa chọn</option>
          {choices.map((i) => (
            <option key={i.id} value={i.id}>
              {i.position}. {i.name}
            </option>
          ))}
          <option value="none">Không đưa vào hồ sơ</option>
        </select>
      </label>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
