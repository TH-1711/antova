import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { api, latestDone } from '@/lib/api';
import type { Bid } from '@/lib/bids';
import { dossiersApi } from '@/lib/dossiersApi';
import { causeLabel, isRecorded, lostChoices } from '@/lib/lossReasons';
import { isUsable } from '@/lib/requirementRules';
import { riskApi, type LossCase } from '@/lib/risks';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { LossReasonForm } from './LossReasonForm';

/** Ca đã ghi, yêu cầu của gói và kết quả chấm lúc nộp. Gói chưa trích hoặc chưa chấm thì phần đó rỗng. */
async function loadLoss(bid: Bid, signal: AbortSignal) {
  const [cases, extractions, score] = await Promise.all([
    riskApi.casesOfBid(bid.id, signal),
    api.extractions(bid.tender.id, signal),
    dossiersApi.savedScore(bid.id, signal),
  ]);
  const requirements = latestDone(extractions)?.requirements.filter(isUsable) ?? [];
  return { cases, choices: lostChoices(requirements, score?.results ?? []) };
}

function RecordedCase({ item, pending, onRemove }: { item: LossCase; pending: boolean; onRemove: () => void }) {
  const subject = item.requirement?.name ?? 'Cả gói thầu';
  return (
    <li className="grid gap-2 py-3">
      <div className="flex flex-wrap items-center gap-2">
        <p className="min-w-0 font-semibold wrap-anywhere">{subject}</p>
        {item.cause && <Tag tone="danger">{causeLabel(item.cause)}</Tag>}
        {item.missedClarification && <Tag tone="warning">Không trả lời làm rõ</Tag>}
      </div>
      <p className="wrap-anywhere">{item.reason}</p>
      <p className="wrap-anywhere">
        <span className="text-success font-semibold">Cách né: </span>
        {item.lesson}
      </p>
      <div>
        <ConfirmButton
          label={`Xóa lý do trượt ở ${subject}`}
          question="Xóa lý do này? Gói sau sẽ không được nhắc về nó nữa."
          busy={pending}
          onConfirm={onRemove}
        >
          Xóa
        </ConfirmButton>
      </div>
    </li>
  );
}

type ListProps = { cases: LossCase[]; onRemoved: () => void };

function RecordedCases({ cases, onRemoved }: ListProps) {
  const { pending, error, run } = useAction();
  const remove = async (id: string) => {
    if (await run(() => riskApi.removeLossCase(id))) onRemoved();
  };
  return (
    <>
      {error && <Alert>{error}</Alert>}
      <ul aria-label="Lý do trượt đã ghi" className="divide-line grid divide-y">
        {cases.map((c) => (
          <RecordedCase key={c.id} item={c} pending={pending} onRemove={() => void remove(c.id)} />
        ))}
      </ul>
    </>
  );
}

function NothingRecorded({ onAdd }: { onAdd: () => void }) {
  return (
    <EmptyState
      title="Chưa ghi lý do trượt"
      description="Ghi lại để gói sau được nhắc trước khi lặp lại. Chưa có thông báo kết quả thì ghi sau cũng được."
      action={
        <Button variant="primary" onClick={onAdd}>
          Ghi lý do trượt
        </Button>
      }
    />
  );
}

/** Gói đã trượt: ghi lý do để gói sau không lặp lại. Không bắt buộc, vì thông báo kết quả có thể tới sau. */
export function LossReasons({ bid }: { bid: Bid }) {
  const [adding, setAdding] = useState(false);
  const { data, error, reload } = useQuery(`loss|${bid.id}`, (signal) => loadLoss(bid, signal));
  const add = () => setAdding(true);
  const close = () => setAdding(false);
  const saved = () => {
    close();
    reload();
  };

  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return <p role="status">Đang tải lý do trượt…</p>;
  const { cases, choices } = data;
  const left = choices.filter((c) => !isRecorded(c, cases));
  return (
    <Panel
      title="Vì sao gói này trượt?"
      action={!adding && cases.length > 0 && <Button onClick={add}>Ghi thêm lý do</Button>}
    >
      <div className="grid gap-4">
        {adding && <LossReasonForm bid={bid} choices={left} onSaved={saved} onCancel={close} />}
        {!adding && cases.length === 0 && <NothingRecorded onAdd={add} />}
        {cases.length > 0 && <RecordedCases cases={cases} onRemoved={reload} />}
      </div>
    </Panel>
  );
}
