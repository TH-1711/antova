/** Nhãn tiếng Việt của danh mục Agent Builder. Mã phải khớp AgentCatalog ở backend. */
export type Option = { value: string; label: string };

const options = (labels: Record<string, string>): Option[] =>
  Object.entries(labels).map(([value, label]) => ({ value, label }));

export const AGENT_ICONS = options({
  shield: 'Khiên',
  money: 'Tiền',
  award: 'Huy chương',
  truck: 'Xe tải',
  users: 'Nhóm người',
  wrench: 'Cờ lê',
  pen: 'Bút',
  calendar: 'Lịch',
  bot: 'Robot',
  book: 'Sách',
});

export const AGENT_DUTIES = options({
  A02: 'A02 Hồ sơ pháp lý và chứng nhận',
  A03: 'A03 Năng lực tài chính',
  A04: 'A04 Hợp đồng tương tự',
  A05: 'A05 Năng lực nhân sự',
  A06: 'A06 Danh sách thiết bị',
  A07: 'A07 Tài liệu của hãng',
  A08: 'A08 Đề xuất kỹ thuật',
  A09: 'A09 Tiến độ thực hiện',
});

export const DATA_SCOPES = options({
  CAPABILITY: 'Kho năng lực công ty',
  TENDER_DOCUMENT: 'HSMT của gói',
  LOSS_CASES: 'Ca trượt thầu',
  KNOWLEDGE: 'Kho tri thức phòng',
});

export const AGENT_TOOLS = options({
  SEARCH_CAPABILITY: 'Tra kho năng lực',
  CHECK_EXPIRY: 'Kiểm giấy sắp hết hạn',
  RANK_CONTRACTS: 'Xếp hạng hợp đồng tương tự',
  FIND_LOSS_CASES: 'Tìm ca trượt',
  ASK_DOCUMENT: 'Hỏi HSMT',
  PROPOSE_TASK: 'Đề xuất task cho phòng khác',
  SEND_MAIL: 'Gửi mail',
});

/** Xếp theo thứ tự agent làm. */
export const AGENT_STEPS = options({
  READ_REQUIREMENTS: 'Đọc yêu cầu',
  SEARCH_STORE: 'Tra kho',
  USE_TOOLS: 'Dùng tool',
  ASK_IF_MISSING: 'Hỏi nếu thiếu',
  PROPOSE_DELEGATION: 'Đề xuất giao phòng khác',
  DRAFT: 'Soạn bản nháp',
});

export const LOCKED_STEPS = ['Tự soi', 'Nộp duyệt'];
