import { useState } from 'react';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { formatDateTime } from '@/lib/format';
import { newsApi, type InvestorNews } from '@/lib/news';
import { useAction } from '@/lib/useAction';
import { NewsList } from './NewsList';

/** Đã đọc bao nhiêu bài, của những ngày nào. Thiếu dòng này thì "không có tin" dễ bị hiểu là chủ đầu tư không có vấn đề. */
function Coverage({ news }: { news: InvestorNews }) {
  if (news.aiMode === 'MOCK') return <p className="text-muted text-sm">Tin mẫu để xem bố cục, chưa đọc bài báo nào.</p>;
  const days = news.since && news.until ? `, từ ${formatDateTime(news.since)} đến ${formatDateTime(news.until)}` : '';
  return (
    <p className="text-muted max-w-prose text-sm">
      Đã đọc {news.scanned} bài của Báo Đấu thầu{days}. Tin chỉ để tham khảo, không tính vào kết quả chấm.
    </p>
  );
}

function NewsResult({ news }: { news: InvestorNews }) {
  const of = (mention: 'INVESTOR' | 'PROVINCE') => news.items.filter((item) => item.mention === mention);
  return (
    <div className="grid gap-5">
      <div className="grid gap-2">
        {news.items.length > 0 && <AiModeTag mode={news.aiMode} />}
        <Coverage news={news} />
      </div>
      <NewsList
        title={`Nhắc tới tên ${news.investor}`}
        note="Chỉ so theo tên, nên có thể là đơn vị trùng tên ở nơi khác. Xem kỹ trước khi dùng."
        empty="Không có bài nào nhắc tới tên này trong các bài đã đọc. Báo có thể viết tên khác, bạn nên tìm thêm."
        items={of('INVESTOR')}
      />
      <NewsList
        title={`Cùng tỉnh, thành: ${news.province}`}
        empty="Không có bài nào khác nhắc tới tỉnh, thành này."
        items={of('PROVINCE')}
      />
    </div>
  );
}

/** Kết quả không lưu ở máy chủ. Mỗi lần bấm là một lượt AI, nên không tự tải khi mở trang. */
export function NewsPanel({ bidId }: { bidId: string }) {
  const [news, setNews] = useState<InvestorNews>();
  const { pending, error, run } = useAction();
  return (
    <Panel
      title="Tin về chủ đầu tư"
      action={
        <Button
          busy={pending}
          busyLabel="Đang đọc tin…"
          onClick={() => void run(async () => setNews(await newsApi.find(bidId)))}
        >
          {news ? 'Tìm lại' : 'Tìm tin'}
        </Button>
      }
    >
      <div aria-live="polite" className="grid gap-4">
        {error && <Alert>{error}</Alert>}
        {!news && !error && (
          <EmptyState
            title="Chưa tìm tin"
            description="Lấy tin mới của Báo Đấu thầu nhắc tới chủ đầu tư hoặc cùng tỉnh, thành. Mỗi nhãn kèm câu trích trong bài."
          />
        )}
        {news && <NewsResult news={news} />}
      </div>
    </Panel>
  );
}
