import { useOutletContext } from 'react-router';
import type { Execution } from '@/lib/bidStage';

/** Dữ liệu trang gói dự thầu chuyển xuống cho từng tab. */
export type BidOutlet = { row: Execution; reload: () => void };

export const useBid = () => useOutletContext<BidOutlet>();
