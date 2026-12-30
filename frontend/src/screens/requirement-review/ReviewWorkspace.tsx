import type { Requirement } from '@/lib/api';
import { PageStrip } from './PageStrip';
import { ReviewPane } from './ReviewPane';
import { SourcePage } from './SourcePage';
import type { Selection } from './useSelection';

type Props = {
  tenderId: string;
  requirements: Requirement[];
  selected: Requirement;
  selection: Selection;
  redoing: boolean;
  aiMode: 'MOCK' | 'API' | null;
  onSaved: (next: Requirement) => void;
};

/** Ba phần: trang nào có yêu cầu, trang gốc, và khung xét một yêu cầu. Điện thoại thì xếp dọc. */
export function ReviewWorkspace({ tenderId, selected, ...pane }: Props) {
  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-[minmax(0,1fr)_18rem] lg:items-start xl:grid-cols-[5rem_minmax(0,1fr)_20rem]">
      <div className="grid min-w-0 grid-cols-1 gap-4 lg:sticky lg:top-4 xl:contents">
        <PageStrip requirements={pane.requirements} page={selected.page} />
        <SourcePage tenderId={tenderId} page={selected.page} quote={selected.quote} />
      </div>
      <ReviewPane selected={selected} {...pane} />
    </div>
  );
}
