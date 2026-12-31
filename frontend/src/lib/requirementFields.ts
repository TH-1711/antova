/** Loại yêu cầu. Khớp với RequirementField.java của backend, test_requirement_field.py so hai danh sách. */
const LABELS = {
  'bid_security.amount': 'Giá trị bảo đảm dự thầu',
  'bid_security.days': 'Hiệu lực bảo đảm dự thầu',
  'bid.validity_days': 'Hiệu lực hồ sơ dự thầu',
  'bid.alternative_proposal': 'Phương án kỹ thuật thay thế',
  'doc.business_registration': 'Giấy đăng ký doanh nghiệp',
  'doc.delivery_schedule': 'Bảng tiến độ cung cấp',
  'doc.tech_statement': 'Bảng tuyên bố đáp ứng kỹ thuật',
  'doc.technical_evidence': 'Tài liệu chứng minh đáp ứng kỹ thuật',
  'company.revenue': 'Doanh thu của công ty',
  'company.similar_contract_amount': 'Giá trị hợp đồng tương tự',
} as const;

export type RequirementField = keyof typeof LABELS;

const UNSORTED = 'Chưa phân loại';

export const requirementFieldLabel = (field: RequirementField | null) => (field ? LABELS[field] : UNSORTED);

/** Lựa chọn cho ô chọn loại. Giá trị rỗng là bỏ phân loại. */
export const REQUIREMENT_FIELD_OPTIONS = [
  { value: '', label: UNSORTED },
  ...Object.entries(LABELS).map(([value, label]) => ({ value, label })),
];
