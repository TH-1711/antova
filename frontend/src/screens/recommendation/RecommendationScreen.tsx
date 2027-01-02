import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { useParams } from 'react-router';

/** Chỗ của ba phương án tự làm, liên danh, thuê ngoài. Chưa có dữ liệu đối tác nên chưa gợi ý. */
export function RecommendationScreen() {
  const { tenderId = '' } = useParams();
  return (
    <Panel>
      <EmptyState
        title="Chưa có gợi ý phương án"
        description="ANTOVA chưa so được phương án tự làm, liên danh và thuê ngoài cho gói này."
        action={<LinkButton to={`/tenders/${tenderId}/assessment`}>Xem đánh giá năng lực</LinkButton>}
      />
    </Panel>
  );
}
