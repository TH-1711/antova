import { Icon, type IconName } from '@/components/Icon';

/** Đoán hình theo tên yêu cầu để liếc là biết loại giấy. Không khớp thì dùng hình tờ giấy. */
const ICONS: readonly [RegExp, IconName][] = [
  [/bảo đảm|bảo lãnh/i, 'shield'],
  [/bảo hành/i, 'wrench'],
  [/hợp đồng/i, 'clipboard'],
  [/doanh thu|tài chính|vốn/i, 'money'],
  [/đơn dự thầu/i, 'pen'],
  [/giao hàng|tiến độ|thời gian/i, 'truck'],
  [/cán bộ|nhân sự|kỹ sư|kỹ thuật viên/i, 'users'],
  [/giấy phép|chứng nhận|chứng chỉ/i, 'award'],
];

/** Huy hiệu tròn đứng cạnh tên một yêu cầu. Yêu cầu gây loại thì tô đỏ. */
export function RequirementIcon({ name, severity }: { name: string; severity: string }) {
  const fatal = /gây loại/i.test(severity);
  return (
    <span
      className={`grid size-11 shrink-0 place-items-center rounded-full ${fatal ? 'bg-danger/10 text-danger' : 'bg-wash text-primary'}`}
    >
      <Icon name={ICONS.find(([pattern]) => pattern.test(name))?.[1] ?? 'file'} />
    </span>
  );
}
