import { Tag } from '@/components/Tag';

/** Đánh dấu yêu cầu trượt cổng chống bịa: câu trích hoặc ngưỡng chưa được chứng minh. */
export function GuardTag() {
  return <Tag tone="danger">Không đạt cổng</Tag>;
}
