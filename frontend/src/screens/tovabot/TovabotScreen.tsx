import { useSearchParams } from 'react-router';
import { TabLinks } from '@/components/TabLinks';
import { loadInbox } from '@/lib/inbox';
import { useQuery } from '@/lib/useQuery';
import { ChatHome } from './ChatHome';
import { History } from './History';
import { Inbox } from './Inbox';
import { Requests } from './Requests';

const TABS = [
  { key: '', label: 'Trò chuyện', icon: 'message' as const },
  { key: 'inbox', label: 'Hộp việc', icon: 'clipboard' as const },
  { key: 'requests', label: 'Yêu cầu & phản hồi', icon: 'send' as const },
  { key: 'history', label: 'Lịch sử', icon: 'clock' as const },
] as const;

const PAGES = { inbox: Inbox, requests: Requests, history: History };

export function TovabotScreen() {
  const [params] = useSearchParams();
  const active = TABS.find((t) => t.key === params.get('tab')) ?? TABS[0];
  const { data } = useQuery('tova-inbox', loadInbox);
  const items = data?.items ?? [];
  const Page = active.key ? PAGES[active.key] : null;
  return (
    <>
      <TabLinks
        label="Phần của TovaBot"
        variant="pill"
        tabs={TABS.map((t) => ({
          to: t.key ? `/tovabot?tab=${t.key}` : '/tovabot',
          icon: t.icon,
          label: t.key === 'inbox' && items.length > 0 ? `${t.label} (${items.length})` : t.label,
          active: t === active,
        }))}
      />
      {Page ? (
        <>
          <h1 className="sr-only">TovaBot</h1>
          <Page />
        </>
      ) : (
        <ChatHome items={items} />
      )}
    </>
  );
}
