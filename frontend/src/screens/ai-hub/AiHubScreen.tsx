import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { useBidChoice } from '@/lib/useBidChoice';
import { HubList } from './HubList';
import { HubWorkspace } from './HubWorkspace';

function HubDetail() {
  const { selected, bids, error } = useBidChoice();
  return (
    <>
      <BackLink to="/ai-hub">Tất cả AI Hub</BackLink>
      {error && <Alert>{error}</Alert>}
      {!bids && !error && <p role="status">Đang tải gói dự thầu…</p>}
      {bids && !selected && <p>Chưa có gói nào đang dự thầu.</p>}
      {selected && <HubWorkspace key={selected.id} bid={selected} />}
    </>
  );
}

/** Không có ?bid thì hiện danh mục Hub, có thì mở Hub của gói đó. */
export function AiHubScreen() {
  const [params] = useSearchParams();
  return params.has('bid') ? <HubDetail /> : <HubList />;
}
