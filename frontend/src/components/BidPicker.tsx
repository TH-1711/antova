import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { LoadingCard } from '@/components/LoadingCard';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';

type Choice = { id: string; tender: { id: string; code: string; name: string } };

type Props<T extends Choice> = {
  bids?: readonly T[];
  selected?: T;
  error?: string;
  onReload: () => void;
  onChoose: (id: string) => void;
  /** Nội dung cho gói đang chọn. */
  children: (bid: T) => ReactNode;
};

type SelectProps = { bids: readonly Choice[]; selected: Choice; onChoose: (id: string) => void };

function BidSelect({ bids, selected, onChoose }: SelectProps) {
  return (
    <Panel>
      <div className="grid grid-cols-[minmax(0,1fr)] items-end gap-3 sm:grid-cols-[minmax(0,1fr)_auto]">
        <SelectField
          label="Gói đang dự thầu"
          value={selected.id}
          onChange={(e) => onChoose(e.target.value)}
          options={bids.map((b) => ({ value: b.id, label: `${b.tender.code}: ${b.tender.name}` }))}
        />
        <Link
          to={`/tenders/${selected.tender.id}`}
          className="text-primary inline-flex min-h-11 items-center font-semibold hover:underline"
        >
          Mở gói thầu
        </Link>
      </div>
    </Panel>
  );
}

/** Chọn gói đang dự thầu ở đầu TovaBot, AI Hub và Radar Rủi Ro. */
export function BidPicker<T extends Choice>({ bids, selected, error, onReload, onChoose, children }: Props<T>) {
  if (error) return <Alert action={<Button onClick={onReload}>Tải lại</Button>}>{error}</Alert>;
  if (!bids) return <LoadingCard>Đang tải gói dự thầu…</LoadingCard>;
  if (!selected) {
    return (
      <Panel>
        <EmptyState
          title="Chưa có gói nào đang dự thầu"
          description="Mở một gói trong Thông tin thầu rồi bấm Thêm vào dự thầu."
          action={
            <LinkButton to="/tenders">Đến Thông tin thầu</LinkButton>
          }
        />
      </Panel>
    );
  }
  return (
    <>
      <BidSelect bids={bids} selected={selected} onChoose={onChoose} />
      {children(selected)}
    </>
  );
}
