import { Tag } from '@/components/Tag';

/** Cho biết kết quả là dữ liệu mẫu hay do AI thật tạo ra. Kết quả cũ không rõ nguồn thì không hiện gì. */
export function AiModeTag({ mode }: { mode: 'MOCK' | 'API' | null }) {
  if (!mode) return null;
  return (
    <div>
      {mode === 'MOCK' ? <Tag tone="warning">Dữ liệu mẫu, chưa gọi AI</Tag> : <Tag tone="info">AI tạo, cần kiểm tra lại</Tag>}
    </div>
  );
}
