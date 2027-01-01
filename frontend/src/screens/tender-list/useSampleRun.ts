import { useSyncExternalStore } from 'react';
import { useNavigate } from 'react-router';
import { loadSample } from '@/lib/sample';
import { SAMPLE_STEPS } from '@/lib/sampleRun';
import { runState, startRun, subscribeRuns } from '@/lib/sampleRunStore';
import { useSession } from '@/lib/session';
import { useMounted } from '@/lib/useMounted';

/** Chạy chuỗi mẫu, nói bước đang làm. Xong mà người dùng còn ở trang này thì mở màn xác nhận yêu cầu. */
export function useSampleRun() {
  const user = useSession()?.user;
  const owner = user?.id ?? '';
  const isAdmin = user?.role === 'ADMIN';
  const navigate = useNavigate();
  const mounted = useMounted();
  const { step, error } = useSyncExternalStore(subscribeRuns, () => runState(owner));

  const start = () =>
    void startRun(owner, (onStep) => loadSample({ id: owner, isAdmin }, onStep)).then((done) => {
      if (done && mounted.current) void navigate(`/tenders/${done.tenderId}/requirements`);
    });

  return { isAdmin, pending: step !== undefined, error, progress: step && `${SAMPLE_STEPS[step]}…`, start };
}
