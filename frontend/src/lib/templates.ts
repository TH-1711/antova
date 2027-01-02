import { request, requestData, type Page } from '@/lib/api';
import { metricOf } from '@/lib/capabilities';

export type TemplateStatus = 'DRAFT' | 'APPROVED' | 'REJECTED';

/** Dùng đúng một trong hai: metric kèm op, hoặc requirementGroup. */
export type TemplateCondition = {
  metric: string | null;
  requirementGroup: string | null;
  op: '>=' | '<=' | null;
};

export type TemplateContent = TemplateCondition & { title: string };

export type Template = TemplateContent & {
  id: string;
  /** null khi ca gốc đã bị xóa, khi đó vẫn còn lossCaseTitle. */
  lossCaseId: string | null;
  lossCaseTitle: string;
  category: string;
  status: TemplateStatus;
  note: string | null;
  createdAt: string;
  decidedAt: string | null;
};

export type AlertStatus = 'khong_dat' | 'chua_ro';

export type AlertRequirement = {
  id: string;
  name: string;
  page: number;
  quote: string;
  status: AlertStatus;
  severity: string | null;
  reason: string;
};

export type TemplateAlert = TemplateCondition & {
  templateId: string;
  title: string;
  status: AlertStatus;
  lossCaseId: string | null;
  lossCaseTitle: string;
  requirements: AlertRequirement[];
};

export type TemplateAlerts = {
  bidId: string;
  category: string;
  /** 0 là lĩnh vực chưa phát hành gói nào. */
  packVersion: number;
  checked: number;
  unconfirmed: number;
  emptyReason: 'no_checks' | 'no_confirmed_requirements' | null;
  alerts: TemplateAlert[];
};

/** Chỉ số mẫu kiểm dùng được, lấy cùng tên với chỉ số năng lực mà nó so. */
export const TEMPLATE_METRICS = [
  ['avg_revenue', 'finance.avg_revenue'],
  ['net_worth', 'finance.net_worth'],
  ['similar_contract_value', 'contract.similar_value'],
  ['similar_contract_count', 'contract.similar_count'],
  ['key_personnel_count', 'personnel.key_count'],
].map(([value = '', field = '']) => ({ value, label: metricOf(field)?.label ?? value }));

/** Nhóm AI gán cho yêu cầu khi trích, khớp ai-service/app/requirements/criteria.py. */
export const REQUIREMENT_GROUPS = [
  { value: 'hop_le', label: 'Tính hợp lệ' },
  { value: 'bao_dam_du_thau', label: 'Bảo đảm dự thầu' },
  { value: 'tai_chinh', label: 'Tài chính' },
  { value: 'kinh_nghiem', label: 'Kinh nghiệm' },
  { value: 'nhan_su', label: 'Nhân sự' },
  { value: 'ky_thuat', label: 'Kỹ thuật' },
  { value: 'tien_do', label: 'Tiến độ' },
  { value: 'bao_hanh', label: 'Bảo hành' },
  { value: 'giay_to', label: 'Giấy tờ' },
];

/** Chỉ số của công ty so với ngưỡng HSMT yêu cầu. */
export const OPERATORS = [
  { value: '>=', label: 'Từ ngưỡng HSMT trở lên' },
  { value: '<=', label: 'Không vượt ngưỡng HSMT' },
];

const labelIn = (options: readonly { value: string; label: string }[], value: string | null) =>
  options.find((o) => o.value === value)?.label ?? value ?? '';

/** Một dòng nói mẫu kiểm cái gì. */
export function conditionLabel({ metric, requirementGroup, op }: TemplateCondition) {
  if (!metric) return `Nhóm yêu cầu: ${labelIn(REQUIREMENT_GROUPS, requirementGroup)}`;
  return `${labelIn(TEMPLATE_METRICS, metric)} ${labelIn(OPERATORS, op).toLowerCase().replace('hsmt', 'HSMT')}`;
}

export const templateApi = {
  list: (page: number, signal: AbortSignal) => request<Page<Template>>(`/templates?page=${page}`, { signal }),
  create: (lossCaseId: string, content: TemplateContent) =>
    requestData<Template>('/templates', { method: 'POST', body: { lossCaseId, ...content } }),
  update: (id: string, content: TemplateContent) =>
    requestData<Template>(`/templates/${encodeURIComponent(id)}`, { method: 'PUT', body: content }),
  review: (id: string, body: { approved: boolean; note: string }) =>
    requestData<Template>(`/templates/${encodeURIComponent(id)}`, { method: 'PATCH', body }),
  alerts: (bidId: string, signal: AbortSignal) =>
    requestData<TemplateAlerts>(`/dossiers/${encodeURIComponent(bidId)}/alerts`, { signal }),
};
