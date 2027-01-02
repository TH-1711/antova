import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import type { NewsItem, NewsLabel } from '@/lib/news';

const LABELS: Record<NewsLabel, { text: string; tone: 'danger' | 'warning' | 'neutral' }> = {
  LATE_PAYMENT: { text: 'Chậm thanh toán', tone: 'danger' },
  CANCELLED: { text: 'Hủy, dừng thầu', tone: 'danger' },
  COMPLAINT: { text: 'Kiến nghị, vi phạm', tone: 'warning' },
  SCHEDULE_CHANGE: { text: 'Đổi lịch', tone: 'warning' },
  AWARD: { text: 'Mời thầu, kết quả', tone: 'neutral' },
  OTHER: { text: 'Tin khác', tone: 'neutral' },
};

const UNLABELLED = { text: 'Chưa gắn nhãn', tone: 'neutral' } as const;

function NewsRow({ item }: { item: NewsItem }) {
  const { text, tone } = item.label ? LABELS[item.label] : UNLABELLED;
  return (
    <li className="grid min-w-0 gap-1 py-3">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
        <a
          href={item.url}
          target="_blank"
          rel="noreferrer"
          className="text-primary inline-flex min-h-11 min-w-0 items-center font-semibold wrap-anywhere underline"
        >
          {item.title}
        </a>
        <Tag tone={tone}>{text}</Tag>
      </div>
      {item.quote ? (
        <p className="max-w-prose italic wrap-anywhere">“{item.quote}”</p>
      ) : (
        <p className="text-muted max-w-prose">AI chưa đưa được câu trích đúng trong bài. Bạn mở bài để đọc.</p>
      )}
      <p className="text-muted text-sm">Báo Đấu thầu, {formatDateTime(item.publishedAt)}</p>
    </li>
  );
}

type Props = { title: string; note?: string; empty: string; items: NewsItem[] };

/** Một nhóm tin. Trống thì nói rõ là không có, để không ai hiểu tin nhóm khác là của nhóm này. */
export function NewsList({ title, note, empty, items }: Props) {
  return (
    <section className="min-w-0">
      <h3 className="font-semibold wrap-break-word">{title}</h3>
      {items.length === 0 ? (
        <p className="text-muted mt-1 max-w-prose">{empty}</p>
      ) : (
        <>
          {note && <p className="text-muted mt-1 max-w-prose text-sm">{note}</p>}
          <ul className="divide-line border-line mt-2 divide-y border-t">
            {items.map((item) => (
              <NewsRow key={item.url} item={item} />
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
