import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import type { Bid } from '@/lib/bids';
import { STAGES, type DossierStage } from '@/lib/dossiers';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';

/** Đã xong là ô đặc, đang ở là ô đặc cao hơn, chưa tới là ô rỗng, chưa có chức năng là ô viền đứt. */
const STYLES = {
  done: 'h-3 border-success bg-success',
  current: 'h-5 border-primary bg-primary',
  next: 'h-3 border-control bg-surface',
  unbuilt: 'h-3 border-control bg-surface border-dashed',
};

const UNBUILT = STAGES.filter((s) => s.unbuilt)
  .map((s) => s.label)
  .join(', ');

/** Xác định theo vị trí, giống StageBar ở trang hồ sơ. */
function stateOf(at: number, current: number): keyof typeof STYLES {
  if (at === current) return 'current';
  if (STAGES[at]?.unbuilt) return 'unbuilt';
  return at < current ? 'done' : 'next';
}

function Meter({ stage }: { stage: DossierStage }) {
  const current = STAGES.findIndex((s) => s.id === stage);
  return (
    <div className="grid w-32 max-w-full gap-1">
      <div aria-hidden="true" className="grid h-5 grid-cols-7 items-center gap-1">
        {STAGES.map(({ id }, at) => (
          <span key={id} className={`border-2 ${STYLES[stateOf(at, current)]}`} />
        ))}
      </div>
      <p className="text-sm font-semibold">
        {current + 1}/{STAGES.length} {STAGES[current]?.label}
        <span className="sr-only">. Chưa có chức năng: {UNBUILT}</span>
      </p>
    </div>
  );
}

/** Giai đoạn của một hồ sơ trong danh sách gói dự thầu. Mỗi dòng tự tải, lỗi dòng nào báo ở dòng đó. */
export function StageMeter({ bid }: { bid: Bid }) {
  const { data, error, reload } = useQuery(`stage:${bid.id}:${bid.status}`, (signal) =>
    dossiersApi.stage(bid.id, signal),
  );
  if (error) {
    const retry = (
      <Button aria-label={`Tải lại giai đoạn hồ sơ: ${bid.tender.name}`} onClick={reload}>
        Tải lại
      </Button>
    );
    return <Alert action={retry}>{error}</Alert>;
  }
  if (!data) {
    return (
      <p role="status" className="text-muted text-sm">
        Đang tải giai đoạn…
      </p>
    );
  }
  return <Meter stage={data} />;
}

/** Chú thích chung cho mọi thanh giai đoạn. */
export function StageNote() {
  return <p className="text-muted text-sm">Ô viền đứt là bước chưa có chức năng: {UNBUILT}.</p>;
}
