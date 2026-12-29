import { EmptyState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';

/** Chỗ giữ của screen chưa dựng. Dựng screen thật thì bỏ component này khỏi screen đó. */
export function ComingSoon({ title, plan }: { title: string; plan: string }) {
  return (
    <>
      <PageHeader title={title} />
      <Panel>
        <EmptyState title="Màn hình này chưa được dựng" description={plan} />
      </Panel>
    </>
  );
}
