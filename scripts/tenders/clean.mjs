// Đổi bản ghi thô trong data/raw sang đúng 7 trường của API nhập gói thầu. Hàm thuần, không đọc ghi file.

const CATEGORIES = new Map([
  ['phan_mem', 'Phần mềm'],
  ['xay_lap', 'Xây lắp'],
  ['thiet_bi', 'Thiết bị'],
  ['dich_vu', 'Dịch vụ'],
]);
const HCM = /^(?:(?:thành phố|tp\.?) ?)?(?:hồ chí minh|hcm)$/i;
const ZONED = /^\d{4}-\d{2}-(\d{2})T\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?(?:Z|[+-]\d{2}:?\d{2})$/;

const text = (value) => (typeof value === 'string' ? value.normalize('NFC').replace(/\s+/g, ' ').trim() : '');

/** Cắt theo giới hạn cột, không để lại nửa ký tự (surrogate) hay khoảng trắng ở cuối. */
function cut(value, max) {
  if (value.length <= max) return value;
  return value.slice(0, max).replace(/[\uD800-\uDBFF]$/, '').trim();
}

function provinceOf(value) {
  const name = text(value);
  if (HCM.test(name)) return 'TP. Hồ Chí Minh';
  return name.replace(/^(?:tỉnh|thành phố) /i, '');
}

/** Thời điểm ISO UTC, hoặc null khi không đọc được hay thiếu múi giờ. */
function instantOf(value) {
  const match = ZONED.exec(text(value));
  if (!match) return null;
  const [source, day] = match;
  const time = Date.parse(source);
  // Date tự đẩy 30/02 sang tháng 3, nên kiểm ngày đó có thật trong tháng.
  const realDay = new Date(`${source.slice(0, 10)}T00:00:00Z`).getUTCDate() === Number(day);
  return realDay && !Number.isNaN(time) ? new Date(time).toISOString() : null;
}

const convert = (source) => ({
  code: text(source.tender_id).toUpperCase(),
  name: cut(text(source.title), 500),
  investor: cut(text(source.buyer), 300),
  category: CATEGORIES.get(text(source.field)) ?? 'Khác',
  province: provinceOf(source.province),
  estimatedPrice: source.price_vnd,
  closingAt: instantOf(source.deadline),
});

/** Lý do loại, hoặc undefined khi API nhận được gói này. */
function problemOf({ code, name, investor, province, estimatedPrice, closingAt }) {
  const checks = [
    [!code, 'Thiếu mã gói thầu.'],
    [code.length > 30, 'Mã gói thầu dài hơn 30 ký tự.'],
    [!name, 'Thiếu tên gói thầu.'],
    [!investor, 'Thiếu chủ đầu tư.'],
    [!province, 'Thiếu tỉnh, thành.'],
    [province.length > 100, 'Tên tỉnh, thành dài hơn 100 ký tự.'],
    [!(Number.isFinite(estimatedPrice) && estimatedPrice > 0), 'Giá gói thầu phải là số lớn hơn 0.'],
    [estimatedPrice >= 1e18, 'Giá gói thầu vượt mức cột lưu được (từ 1e18 trở lên).'],
    [!closingAt, 'Hạn đóng thầu không đọc được hoặc thiếu múi giờ.'],
  ];
  return checks.find(([bad]) => bad)?.[1];
}

/** Trùng mã thì giữ bản lấy về mới nhất, bằng nhau thì bản sau. Chỉ bản hợp lệ mới được đè. */
export function cleanTenders(records) {
  const kept = new Map();
  const rejected = [];
  for (const record of records) {
    const source = record ?? {};
    const tender = convert(source);
    const reason = problemOf(tender);
    if (reason) {
      rejected.push({ code: text(source.tender_id), reason });
      continue;
    }
    const fetchedAt = Date.parse(text(source.fetched_at)) || -Infinity;
    if (fetchedAt >= (kept.get(tender.code)?.fetchedAt ?? -Infinity)) kept.set(tender.code, { tender, fetchedAt });
  }
  return { tenders: [...kept.values()].map((entry) => entry.tender), rejected };
}
