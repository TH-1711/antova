import { useState } from 'react';
import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import type { CapabilityFile, FileExtraction } from '@/lib/capabilities';
import { ProposalItem } from './ProposalItem';
import type { Extraction } from './useExtraction';

type Props = { extraction: Extraction; files: CapabilityFile[] };

/** Kết quả trích chỉ số của một file. Chưa bấm trích thì không hiện gì. */
export function ExtractionPanel({ extraction, files }: Props) {
  const { file, result, run, pending, error, start } = extraction;
  if (!file) return null;
  return (
    <Panel title={`Chỉ số trích từ ${file.fileName}`}>
      <div aria-live="polite" className="grid gap-4">
        {pending && (
          <p role="status" className="text-muted py-6 text-center">
            Đang đọc file và trích chỉ số…
          </p>
        )}
        {error && <Alert action={<Button onClick={() => start(file)}>Thử lại</Button>}>{error}</Alert>}
        {result && <Proposals key={run} result={result} fileId={file.id} files={files} />}
      </div>
    </Panel>
  );
}

function Proposals({ result, fileId, files }: { result: FileExtraction; fileId: string; files: CapabilityFile[] }) {
  // Một lúc chỉ mở một form, để trang chỉ có một nút lưu.
  const [open, setOpen] = useState<number>();
  return (
    <>
      <AiModeTag mode={result.aiMode} />
      {result.unreadPages.length > 0 && (
        <p className="text-warning text-sm">Không đọc được trang {result.unreadPages.join(', ')}.</p>
      )}
      {result.dropped > 0 && (
        <p className="text-warning text-sm">Đã bỏ {result.dropped} đề xuất vì câu trích hoặc con số không khớp file.</p>
      )}
      {result.facts.length === 0 && (
        <EmptyState title="Không thấy chỉ số nào" description="Bạn có thể thêm tay ở mục “Chỉ số chấm hồ sơ”." />
      )}
      <ul className="divide-line grid divide-y">
        {result.facts.map((proposal, index) => (
          <ProposalItem
            key={`${proposal.field}|${proposal.value}|${proposal.page}`}
            proposal={proposal}
            fileId={fileId}
            files={files}
            open={open === index}
            onOpen={() => setOpen(index)}
            onClose={() => setOpen(undefined)}
          />
        ))}
      </ul>
    </>
  );
}
