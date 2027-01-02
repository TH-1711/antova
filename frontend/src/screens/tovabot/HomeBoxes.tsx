import { ActionLink } from '@/components/ActionLink';
import { Link } from 'react-router';
import { EmptyState } from '@/components/EmptyState';
import { Icon } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { daysLeft } from '@/lib/format';
import { HUB_STATE, hubApi, hubLink, hubStateOf, type HubSummary } from '@/lib/hubs';
import type { InboxItem } from '@/lib/inbox';
import { useQuery } from '@/lib/useQuery';

const MORE = 'text-primary font-semibold hover:underline';

export function TodoBox({ items }: { items: readonly InboxItem[] }) {
  return (
    <Panel
      title="Việc cần làm"
      icon="list"
      action={
        <Link to="/tovabot?tab=inbox" className={MORE}>
          {items.length} việc
        </Link>
      }
    >
      {items.length === 0 && <EmptyState title="Chưa có việc nào cần bạn xử lý" />}
      <ul className="divide-line grid divide-y">
        {items.slice(0, 3).map((item) => (
          <li key={item.id}>
            <Link to={item.to} className="hover:text-primary flex items-center gap-3 py-3">
              <span className="bg-wash text-primary rounded-control grid size-9 shrink-0 place-items-center">
                <Icon name={item.due ? 'clock' : 'alert'} />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block font-semibold wrap-break-word">{item.title}</span>
                <span className="text-muted block text-xs">{item.detail}</span>
              </span>
              <Icon name="next" />
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  );
}

function progress(hub: HubSummary) {
  const total = Object.values(hub.tasks).reduce((n, count) => n + (count ?? 0), 0);
  const done = total > 0 ? `${hub.tasks.DONE ?? 0}/${total} việc đã đóng` : 'Chưa có việc';
  return `${done} · ${daysLeft(hub.bid.tender.closingAt)}`;
}

export function HubBox() {
  const { data } = useQuery('tova-hubs', (signal) => hubApi.list(1, signal, 100));
  const hubs = data?.data.filter((h) => h.bid.status === 'PREPARING').slice(0, 3) ?? [];
  return (
    <Panel
      title="Tiến độ các Hub"
      icon="network"
      action={
        <ActionLink to="/ai-hub" icon="next">
          Xem tất cả
        </ActionLink>
      }
    >
      {data && hubs.length === 0 && <EmptyState title="Chưa có gói nào đang soạn" />}
      <ul className="divide-line grid divide-y">
        {hubs.map((hub) => {
          const state = HUB_STATE[hubStateOf(hub)];
          return (
            <li key={hub.bid.id} className="flex items-center justify-between gap-3 py-3">
              <Link to={hubLink(hub.bid.id)} className="hover:text-primary min-w-0">
                <span className="block font-semibold wrap-break-word">{hub.bid.tender.name}</span>
                <span className="text-muted block text-xs">{progress(hub)}</span>
              </Link>
              <Tag tone={state.tone}>{state.label}</Tag>
            </li>
          );
        })}
      </ul>
    </Panel>
  );
}
