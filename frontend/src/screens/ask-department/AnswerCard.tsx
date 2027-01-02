import { AiModeTag } from '@/components/AiModeTag';
import { Tag } from '@/components/Tag';
import type { Consultation } from '@/lib/consultations';
import { formatDate, formatDateTime } from '@/lib/format';
import { DraftTaskForm } from './DraftTaskForm';

function sourceName({ title, version, expiresOn }: Consultation['citations'][number]) {
  const parts = [title, version ? `bản ${version}` : '', expiresOn ? `hiệu lực đến ${formatDate(expiresOn)}` : ''];
  return parts.filter(Boolean).join(', ');
}

export function AnswerCard({ item, bidId }: { item: Consultation; bidId: string | null }) {
  return (
    <li className="rounded-panel border-line bg-surface grid min-w-0 gap-3 border p-4">
      <div>
        <p className="font-semibold wrap-break-word">{item.question}</p>
        <p className="text-muted text-sm">{formatDateTime(item.createdAt)}</p>
      </div>
      <div className="flex flex-wrap gap-2">
        <Tag tone={item.found ? 'info' : 'warning'}>
          {item.found ? 'AI tư vấn, chưa phải xác nhận của phòng' : 'Chưa có căn cứ'}
        </Tag>
        <AiModeTag mode={item.aiMode} />
      </div>
      <p className="whitespace-pre-wrap wrap-break-word">{item.answer}</p>
      {item.citations.length > 0 && (
        <div className="grid gap-1 text-sm">
          <p className="font-semibold">Căn cứ</p>
          <ul className="grid gap-1">
            {item.citations.map((c, i) => (
              <li key={i} className="text-muted min-w-0 wrap-break-word">
                {sourceName(c)}: “{c.quote}”
              </li>
            ))}
          </ul>
        </div>
      )}
      {bidId && <DraftTaskForm item={item} bidId={bidId} />}
    </li>
  );
}
