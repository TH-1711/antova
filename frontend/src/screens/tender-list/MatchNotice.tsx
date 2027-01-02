import { Tag } from '@/components/Tag';

/** Nói rõ điểm còn là mẫu, và nhắc khai khẩu vị khi chưa có. */
export function MatchNotice({ hasProfile }: { hasProfile: boolean }) {
  return (
    <div className="grid justify-items-start gap-2">
      <Tag tone="warning">Điểm mẫu</Tag>
      <p className="text-muted max-w-prose">
        {hasProfile
          ? 'Lọc và lý do loại tính trên máy chủ. Điểm là điểm mẫu, có cộng trừ theo các gói công ty từng bỏ hoặc tham gia.'
          : 'Bạn chưa khai khẩu vị nên chưa gói nào bị loại theo tiêu chí và chưa có điểm. Thứ hạng chỉ theo các gói công ty từng bỏ hoặc tham gia.'}
      </p>
    </div>
  );
}
