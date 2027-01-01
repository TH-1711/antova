import { Link } from 'react-router';
import { AskForm } from '@/components/AskForm';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { QuestionList } from '@/components/QuestionList';
import { useQuestions } from '@/lib/useQuestions';
import type { useTenderBid } from './useTenderBid';

/** Trang này đã dài nên chỉ hiện vài câu mới nhất, phần còn lại xem ở TovaBot. */
const SHOWN = 3;

type Props = { tenderId: string; tenderBid: ReturnType<typeof useTenderBid> };

/** Khung hỏi đáp của gói. Lỗi tải lượt dự thầu do BidSection báo, ở đây ẩn đi. */
export function AskPanel({ tenderId, tenderBid: { bid, loaded, error } }: Props) {
  if (error || !loaded) return null;
  return (
    <Panel title="Hỏi TovaBot">
      {bid ? (
        <Chat key={bid.id} bidId={bid.id} />
      ) : (
        <EmptyState
          title="Chưa hỏi được TovaBot về gói này"
          description="Gói chưa có trong Quản lý dự thầu. Thêm vào dự thầu ở trang gói thầu rồi quay lại đây."
          action={<LinkButton to={`/tenders/${tenderId}`}>Đến trang gói thầu</LinkButton>}
        />
      )}
    </Panel>
  );
}

function Chat({ bidId }: { bidId: string }) {
  const chat = useQuestions(bidId);
  return (
    <div className="grid grid-cols-1 gap-4">
      {/* TODO(M2-28): TovaBot chưa đọc file đã tải lên hồ sơ. Khi backend đưa nội dung file vào câu hỏi thì bỏ câu này. */}
      <p className="text-muted max-w-prose text-sm">TovaBot chưa đọc các file bạn tải lên hồ sơ.</p>
      <AskForm {...chat} />
      <QuestionList questions={chat.runs.slice(0, SHOWN)} loaded={chat.loaded} error={chat.error} />
      {chat.runs.length > SHOWN && (
        <Link
          to={`/tovabot?bid=${bidId}`}
          className="text-primary inline-flex min-h-11 items-center font-semibold underline"
        >
          Xem tất cả {chat.runs.length} câu hỏi ở TovaBot
        </Link>
      )}
    </div>
  );
}
