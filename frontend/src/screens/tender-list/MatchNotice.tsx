import { Tag } from '@/components/Tag';

/** Nói rõ phần lọc và chấm điểm là giả lập, và nhắc khai khẩu vị khi chưa có. */
export function MatchNotice({ hasProfile }: { hasProfile: boolean }) {
  return (
    <div className="grid justify-items-start gap-2">
      <Tag tone="warning">Dữ liệu mẫu</Tag>
      <p className="text-muted max-w-prose">
        {hasProfile
          ? 'Lọc, lý do loại và điểm đang được tính thử trên trình duyệt, chưa phải kết quả xếp hạng thật.'
          : 'Bạn chưa khai khẩu vị nên chưa gói nào bị loại theo tiêu chí và chưa có điểm.'}
      </p>
    </div>
  );
}
