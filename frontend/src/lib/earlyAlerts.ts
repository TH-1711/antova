import { request, type Page } from '@/lib/api';

/** Một kế hoạch lựa chọn nhà thầu được báo sớm. sample bật nghĩa là máy chủ đang trả dữ liệu mẫu. */
export type EarlyAlert = {
  id: string;
  planCode: string;
  name: string;
  investor: string;
  category: string;
  province: string;
  estimatedPrice: number;
  /** Ngày đầu tháng dự kiến mời thầu, dạng yyyy-mm-dd. */
  expectedMonth: string;
  sourceUrl: string | null;
  sample: boolean;
  preparations: { task: string; sample: boolean }[];
};

export const earlyAlertApi = {
  list: (page: number, signal: AbortSignal) =>
    request<Page<EarlyAlert>>(`/early-alerts?page=${page}&perPage=20`, { signal }),
};
