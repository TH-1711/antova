import type { ReactNode } from 'react';
import type { IconName } from './Icon';

/** Màu theo loại việc: thêm mới, sửa, xóa. Việc khác giữ nút viền trung tính. */
export type Tone = 'secondary' | 'add' | 'edit' | 'remove';

type Look = { icon: IconName; tone: Tone };

// Xét theo chữ đầu nhãn, dòng trên được ưu tiên: "Bỏ duyệt" phải đứng trước "Bỏ".
const RULES: readonly [readonly string[], IconName, Tone][] = [
  [['Bỏ duyệt', 'Bỏ NO GO', 'Bỏ thay đổi', 'Quay lại', 'Khôi phục'], 'undo', 'secondary'],
  [['Xóa', 'Xoá', 'Gỡ', 'Bỏ', 'Cho ra'], 'trash', 'remove'],
  [['Từ chối'], 'x', 'remove'],
  [['Thêm', 'Tạo', 'Đăng ký'], 'plus', 'add'],
  [['Sửa', 'Đổi', 'Yêu cầu', 'Ghi'], 'pen', 'edit'],
  [['Lưu'], 'save', 'secondary'],
  [['Duyệt', 'Phê duyệt', 'Xác nhận', 'Đánh dấu', 'Đánh giá', 'Dùng', 'Cho phép', 'GO'], 'check', 'secondary'],
  [['Gửi', 'Hỏi', 'Giao'], 'send', 'secondary'],
  [['Tải lại', 'Chạy lại'], 'refresh', 'secondary'],
  [['Tải lên', 'Tải hồ sơ lên'], 'upload', 'secondary'],
  [['Tải'], 'download', 'secondary'],
  [['Hủy', 'Huỷ', 'Đóng', 'Giữ lại', 'Thu', 'NO GO'], 'x', 'secondary'],
  [['Đăng nhập', 'Tiếp', 'Sau'], 'next', 'secondary'],
  [['Trước'], 'back', 'secondary'],
  [['Mở khóa'], 'unlock', 'secondary'],
  [['Mở'], 'open', 'secondary'],
  [['Xem'], 'eye', 'secondary'],
  [['Quét', 'Trích', 'Soạn', 'Đề xuất'], 'sparkles', 'secondary'],
  [['Chạy', 'Bắt đầu'], 'play', 'secondary'],
  [['Tìm'], 'search', 'secondary'],
  [['Bật', 'Tắt', 'Ngừng'], 'power', 'secondary'],
  [['Cấu hình', 'Khẩu vị', 'Khai'], 'sliders', 'secondary'],
  [['Về', 'Các gói'], 'back', 'secondary'],
  [['Đến'], 'next', 'secondary'],
  [['Đưa lại'], 'undo', 'secondary'],
  [['Đưa vào', 'Cuộc trò chuyện mới'], 'plus', 'add'],
  [['Thử lại', 'Chấm lại', 'Nạp lại'], 'refresh', 'secondary'],
  [['Phù hợp,', 'Tham gia', 'Chốt', 'Kiểm tra'], 'check', 'secondary'],
  [['Không'], 'x', 'secondary'],
  [['Nộp'], 'send', 'secondary'],
  [['AI'], 'sparkles', 'secondary'],
  [['Lịch sử', 'Ẩn', 'Để sau'], 'clock', 'secondary'],
  [['Số liệu'], 'database', 'secondary'],
  [['Thư viện'], 'book', 'secondary'],
  [['Bộ hồ sơ'], 'folder', 'secondary'],
  [['Radar'], 'radar', 'secondary'],
  [['Khóa'], 'shield', 'secondary'],
  [['Chép'], 'clipboard', 'secondary'],
];

const isText = (node: ReactNode) => typeof node === 'string' || typeof node === 'number';

/** Icon và màu của nút chỉ có chữ. Nút đã tự vẽ icon thì trả về undefined. */
export function lookOf(children: ReactNode): Look | undefined {
  const parts = Array.isArray(children) ? (children as ReactNode[]) : [children];
  if (!parts.every(isText)) return undefined;
  const text = parts.join('').trim();
  const rule = RULES.find(([words]) => words.some((w) => text === w || text.startsWith(`${w} `)));
  return rule && { icon: rule[1], tone: rule[2] };
}
