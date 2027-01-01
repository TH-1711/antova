import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Draft } from '@/lib/aiHub';
import { formatDateTime } from '@/lib/format';
import { AGENT_STATES } from '@/lib/agents';

type Props = {
  /** Các bản đã soạn xong, mới nhất ở trên. */
  versions: Draft[];
  shownId?: string;
  onShow: (id: string) => void;
};

export function VersionList({ versions, shownId, onShow }: Props) {
  return (
    <Panel title="Phiên bản">
      {versions.length === 0 && <p className="text-muted">Chưa có phiên bản nào.</p>}
      <ol className="grid gap-2">
        {versions.map((v, i) => (
          <li key={v.id}>
            <button
              type="button"
              aria-pressed={v.id === shownId}
              onClick={() => onShow(v.id)}
              className="border-line rounded-control aria-pressed:border-primary aria-pressed:bg-wash grid w-full justify-items-start gap-1 border p-3 text-left"
            >
              <span className="font-semibold">Phiên bản {versions.length - i}</span>
              <span className="text-muted text-xs">{formatDateTime(v.createdAt)}</span>
              <Tag tone={AGENT_STATES[v.review].tone}>{AGENT_STATES[v.review].label}</Tag>
              {v.reviewNote && <span className="wrap-break-word">Ghi chú: {v.reviewNote}</span>}
            </button>
          </li>
        ))}
      </ol>
    </Panel>
  );
}
