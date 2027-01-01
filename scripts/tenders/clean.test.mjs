import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { test } from 'node:test';
import { cleanTenders } from './clean.mjs';

const LABELS = ['Phần mềm', 'Xây lắp', 'Thiết bị', 'Dịch vụ', 'Khác'];
const HCM = 'TP. Hồ Chí Minh';

const raw = (over = {}) => ({
  tender_id: 'IB2600000001',
  title: 'Mua sắm máy chủ',
  buyer: 'Bệnh viện A',
  field: 'thiet_bi',
  province: 'An Giang',
  price_vnd: 900000000,
  deadline: '2027-01-12T09:00:00+07:00',
  fetched_at: '2027-01-01T20:00:00+07:00',
  source_url: 'https://example.com/goi',
  files: [],
  ...over,
});
const clean = (over) => cleanTenders([raw(over)]);
const only = (over) => clean(over).tenders[0];
const namesOf = (...records) => cleanTenders(records).tenders.map((t) => t.name);

function assertRejected(over, code = 'IB2600000001') {
  const { tenders, rejected } = clean(over);
  const label = JSON.stringify(over).slice(0, 80);
  assert.deepEqual(tenders, [], label);
  assert.equal(rejected.length, 1, label);
  assert.equal(rejected[0].code, code, label);
  assert.match(rejected[0].reason, /[^\x00-\x7F]/, `lý do phải là tiếng Việt: ${label}`);
}

test('đổi bản ghi thô sang đúng 7 trường của API nhập', () => {
  assert.deepEqual(clean(), {
    tenders: [{
      code: 'IB2600000001', name: 'Mua sắm máy chủ', investor: 'Bệnh viện A', category: 'Thiết bị',
      province: 'An Giang', estimatedPrice: 900000000, closingAt: '2027-01-12T02:00:00.000Z',
    }],
    rejected: [],
  });
  assert.deepEqual(cleanTenders([]), { tenders: [], rejected: [] });
});

test('record rác bị loại chứ không làm ném lỗi', () => {
  const junk = [null, undefined, 7, 'chuỗi', true, [], {}];
  const { tenders, rejected } = cleanTenders([...junk, raw()]);
  assert.equal(tenders.length, 1);
  assert.equal(rejected.length, junk.length);
  for (const row of rejected) {
    assert.equal(row.code, '');
    assert.ok(typeof row.reason === 'string' && row.reason.trim());
  }
});

test('chuẩn hóa NFC, gộp khoảng trắng và trim mọi chuỗi', () => {
  const messy = (text) => `  \t${text.replaceAll(' ', ' \n\u00a0 ')}  `.normalize('NFD');
  const tender = only({
    tender_id: ' ib2600000001 ', title: messy('Mua sắm máy chủ'), buyer: messy('Bệnh viện Đa khoa'),
    province: messy('Thành phố Hồ Chí Minh'),
  });
  assert.equal(tender.code, 'IB2600000001');
  assert.equal(tender.name, 'Mua sắm máy chủ');
  assert.equal(tender.investor, 'Bệnh viện Đa khoa');
  assert.equal(tender.province, HCM);
});

test('mã viết hoa, thiếu hoặc dài hơn 30 thì loại', () => {
  const longest = 'ib'.padEnd(30, '1');
  assert.equal(only({ tender_id: longest }).code, longest.toUpperCase());
  assertRejected({ tender_id: 'ib'.padEnd(31, '1') }, 'ib'.padEnd(31, '1'));
  assertRejected({ tender_id: undefined }, '');
  assertRejected({ tender_id: '' }, '');
});

test('thiếu tên, chủ đầu tư hoặc tỉnh thì loại', () => {
  for (const key of ['title', 'buyer', 'province']) {
    for (const value of [undefined, null, '', '  \n ']) assertRejected({ [key]: value });
  }
});

test('tên, chủ đầu tư, tỉnh không vượt giới hạn cột', () => {
  assert.equal(only({ title: 'a'.repeat(500) }).name, 'a'.repeat(500));
  assert.equal(only({ title: 'a'.repeat(501) }).name, 'a'.repeat(500));
  assert.ok(only({ title: 'ab '.repeat(300) }).name.length <= 500);
  assert.equal(only({ buyer: 'b'.repeat(300) }).investor, 'b'.repeat(300));
  // Quá dài thì cắt hay loại đều được, miễn không lọt chuỗi API sẽ từ chối cả lô.
  for (const tender of clean({ buyer: 'b'.repeat(301) }).tenders) assert.ok(tender.investor.length <= 300);
  for (const tender of clean({ province: 'p'.repeat(101) }).tenders) assert.ok(tender.province.length <= 100);
});

test('lĩnh vực đổi sang nhãn, giá trị lạ hoặc thiếu thành Khác', () => {
  const cases = { phan_mem: 'Phần mềm', xay_lap: 'Xây lắp', thiet_bi: 'Thiết bị', dich_vu: 'Dịch vụ', khac: 'Khác' };
  for (const [field, label] of Object.entries(cases)) assert.equal(only({ field }).category, label);
  for (const field of ['la_lam', '', undefined, null, 5, 'constructor', 'toString', '__proto__']) {
    assert.equal(only({ field }).category, 'Khác', String(field));
  }
});

test('gộp cách viết TP. Hồ Chí Minh và bỏ tiền tố Tỉnh, Thành phố', () => {
  const cases = {
    'Hồ Chí Minh': HCM, 'TP Hồ Chí Minh': HCM, 'Thành phố Hồ Chí Minh': HCM, [HCM]: HCM,
    'Thành phố Hà Nội': 'Hà Nội', 'Tỉnh Nghệ An': 'Nghệ An', 'Hà Tĩnh': 'Hà Tĩnh',
  };
  for (const [input, expected] of Object.entries(cases)) {
    assert.equal(only({ province: input }).province, expected, input);
    assert.equal(only({ province: input.normalize('NFD') }).province, expected, `NFD ${input}`);
  }
});

test('giá phải là số hữu hạn lớn hơn 0', () => {
  for (const price of [0, -1, Number.NaN, Number.POSITIVE_INFINITY, '900000000', null, undefined]) {
    assertRejected({ price_vnd: price });
  }
  assert.equal(only({ price_vnd: 1830260492273 }).estimatedPrice, 1830260492273);
});

test('hạn đóng thầu phải đọc được và có múi giờ', () => {
  assert.equal(only({ deadline: '2027-01-12T09:00:00Z' }).closingAt, '2027-01-12T09:00:00.000Z');
  assert.equal(only({ deadline: '2027-01-12T09:00:00-05:00' }).closingAt, '2027-01-12T14:00:00.000Z');
  const bad = [
    '2027-01-12T09:00:00', '2027-01-12', '12/01/2027 09:00 +07:00', 'mai nhé Z',
    '2027-13-40T09:00:00+07:00', '', null, undefined, 1800000000000,
  ];
  for (const deadline of bad) assertRejected({ deadline });
});

test('trùng mã thì giữ bản fetched_at mới nhất, so theo thời điểm chứ không theo chữ', () => {
  const older = raw({ title: 'Cũ', fetched_at: '2027-01-01T20:00:00+07:00' }); // 13:00Z
  const newer = raw({ title: 'Mới', tender_id: 'ib2600000001', fetched_at: '2027-01-01T14:00:00Z' });
  assert.deepEqual(namesOf(older, newer), ['Mới']);
  assert.deepEqual(namesOf(newer, older), ['Mới']);
});

test('fetched_at thiếu hoặc hỏng là cũ nhất, bằng nhau thì bản sau thắng', () => {
  const dated = raw({ title: 'Có ngày' });
  for (const fetched_at of [undefined, null, '', 'hôm qua']) {
    const undated = raw({ title: 'Không ngày', fetched_at });
    assert.deepEqual(namesOf(dated, undated), ['Có ngày'], String(fetched_at));
    assert.deepEqual(namesOf(undated, dated), ['Có ngày'], String(fetched_at));
  }
  assert.deepEqual(namesOf(raw({ title: 'Trước' }), raw({ title: 'Sau' })), ['Sau']);
  const blank = (title) => raw({ title, fetched_at: undefined });
  assert.deepEqual(namesOf(blank('Trước'), blank('Sau')), ['Sau']);
});

test('bản không hợp lệ không đè bản hợp lệ cùng mã', () => {
  const good = raw({ title: 'Hợp lệ' });
  const bad = raw({ price_vnd: 0, fetched_at: '2027-02-01T00:00:00Z' });
  for (const records of [[good, bad], [bad, good]]) {
    const { tenders, rejected } = cleanTenders(records);
    assert.deepEqual(tenders.map((t) => t.name), ['Hợp lệ']);
    assert.ok(rejected.some((r) => r.code === 'IB2600000001'));
  }
});

test('data/raw thật: đủ 60 gói, không bị loại, tỉnh và lĩnh vực đã chuẩn', () => {
  const dir = new URL('../../data/raw/', import.meta.url);
  const files = readdirSync(dir).filter((name) => name.endsWith('.json'));
  const records = files.map((name) => JSON.parse(readFileSync(new URL(name, dir), 'utf8')));
  const { tenders, rejected } = cleanTenders(records);
  assert.equal(files.length, 60);
  assert.deepEqual(rejected, []);
  assert.equal(tenders.length, 60);
  assert.equal(new Set(tenders.map((t) => t.code)).size, 60);
  assert.equal(tenders.filter((t) => t.province === HCM).length, 10);
  assert.equal(tenders.filter((t) => t.province === 'Hồ Chí Minh').length, 0);
  assert.deepEqual(tenders.filter((t) => !LABELS.includes(t.category)), []);
});
