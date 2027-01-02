// Quy tắc về yêu cầu trượt cổng chống bịa, giống Requirement.isUsable ở backend.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Requirement } from './api';

/** Chỉ điều kiện đã khác bản AI trích mới tính là sửa câu trượt cổng. */
export function conditionRewritten({ edited, condition, originalCondition }: Requirement) {
  return edited && originalCondition?.trim() !== condition.trim();
}

/** Yêu cầu trượt cổng mà chưa ai sửa và xác nhận thì backend không dùng cho bước nào sau đó. */
export const isUsable = (requirement: Requirement) =>
  requirement.guardPassed || (requirement.confirmed && conditionRewritten(requirement));
