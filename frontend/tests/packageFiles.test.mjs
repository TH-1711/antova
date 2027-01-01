// M2-21: các mục trong bộ hồ sơ tải về (lib/packageFiles.ts).
import test from 'node:test';
import assert from 'node:assert/strict';
import { packageEntries, packageName } from '../src/lib/packageFiles.ts';
import { bytes, text } from './helpers/fixtures.mjs';

const TRIAL_LINE = 'Bản duyệt thử: máy chủ chưa ghi nhận lượt duyệt.';
const FORBIDDEN = /[\\/<>:"|?*\u0000-\u001f]|\.\./;

const section = (over = {}) => ({
  title: 'Đơn dự thầu',
  content: 'Kính gửi chủ đầu tư.\nChúng tôi xin dự thầu.',
  aiMode: 'API',
  citations: [{ page: 3, quote: 'Đơn dự thầu theo mẫu số 1' }, { page: 12, quote: 'Hiệu lực 90 ngày' }],
  review: 'APPROVED',
  ...over,
});
const input = (over = {}) => ({
  tender: { code: 'TBMT-2027-001', name: 'Xây trường tiểu học Hòa Bình' },
  drafts: [section()],
  files: [],
  trial: true,
  ...over,
});
const file = (fileName, body = fileName) => ({ fileName, data: bytes(body) });

const names = (entries) => entries.map((e) => e.name);
const read = (entries, name) => text(entries.find((e) => e.name === name).data);
const attached = (files) => packageEntries(input({ files })).filter((e) => e.name.startsWith('tep-dinh-kem/'));
const attachedNames = (...fileNames) => attached(fileNames.map((n) => file(n))).map((e) => e.name.slice('tep-dinh-kem/'.length));
const draftText = (over) => read(packageEntries(input({ drafts: [section(over)] })), 'ban-nhap/1-Đơn dự thầu.txt');
const index = (over) => read(packageEntries(input(over)), 'muc-luc.txt');

test('tên các mục trong zip, đánh số bản nháp theo thứ tự nhận', () => {
  const drafts = [section({ title: 'Đề xuất kỹ thuật' }), section()];
  const entries = packageEntries(input({ drafts, files: [file('Bảng giá.xlsx')] }));
  assert.deepEqual(names(entries).sort(), [
    'ban-nhap/1-Đề xuất kỹ thuật.txt', 'ban-nhap/2-Đơn dự thầu.txt', 'muc-luc.txt', 'tep-dinh-kem/Bảng giá.xlsx',
  ].sort());
  for (const entry of entries) assert.ok(entry.data instanceof Uint8Array, entry.name);
});

test('không có bản nháp và file thì chỉ còn mục lục', () => {
  assert.deepEqual(names(packageEntries(input({ drafts: [] }))), ['muc-luc.txt']);
});

test('dữ liệu file đính kèm giữ nguyên từng byte', () => {
  const data = Uint8Array.from({ length: 512 }, (_, i) => i & 0xff);
  const [entry] = attached([{ fileName: 'scan.pdf', data }]);
  assert.deepEqual(Uint8Array.from(entry.data), data);
});

test('bản nháp: nhãn AI soạn, nội dung, rồi căn cứ theo trang', () => {
  const body = draftText();
  assert.match(body.trimStart().split('\n')[0], /AI soạn/);
  const marks = ['AI soạn', 'Kính gửi chủ đầu tư.', 'Chúng tôi xin dự thầu.', 'Trang 3: Đơn dự thầu theo mẫu số 1', 'Trang 12: Hiệu lực 90 ngày'];
  const at = marks.map((mark) => body.indexOf(mark));
  assert.ok(at.every((pos) => pos >= 0), `thiếu phần: ${marks.filter((_, i) => at[i] < 0)}`);
  assert.deepEqual(at, [...at].sort((a, b) => a - b));
  assert.doesNotMatch(body, /dữ liệu mẫu/i);
});

test('bản nháp MOCK ghi rõ dữ liệu mẫu ở phần mở đầu', () => {
  const body = draftText({ aiMode: 'MOCK' });
  const head = body.slice(0, body.indexOf('Kính gửi'));
  assert.match(head, /AI soạn/);
  assert.match(head, /dữ liệu mẫu/i);
});

test('bản nháp không có aiMode, không có căn cứ', () => {
  const body = draftText({ aiMode: null, citations: [] });
  assert.match(body, /AI soạn/);
  assert.doesNotMatch(body, /dữ liệu mẫu/i);
  assert.doesNotMatch(body, /Trang \d/);
  assert.doesNotMatch(body, /undefined|null/);
});

test('mục lục: mã, tên gói, tên mục, tên file', () => {
  const body = index({ files: [file('Bảo lãnh dự thầu.pdf')] });
  for (const mark of ['TBMT-2027-001', 'Xây trường tiểu học Hòa Bình', 'Đơn dự thầu', 'Bảo lãnh dự thầu.pdf']) {
    assert.ok(body.includes(mark), mark);
  }
});

test('mục lục: ba trạng thái duyệt ghi khác nhau', () => {
  const bodies = ['WAITING', 'APPROVED', 'REJECTED'].map((review) => index({ drafts: [section({ review })] }));
  assert.equal(new Set(bodies).size, 3);
  for (const body of bodies) assert.doesNotMatch(body, /WAITING|APPROVED|REJECTED/);
});

test('mục lục: dòng duyệt thử chỉ có khi máy chủ chưa khóa', () => {
  assert.ok(index({ trial: true }).includes(TRIAL_LINE));
  assert.ok(!index({ trial: false }).includes('Bản duyệt thử'));
});

test('tên tiếng Việt, khoảng trắng, ngoặc giữ nguyên', () => {
  const name = 'Hồ sơ năng lực (bản cuối) - Đợt 2.docx';
  assert.deepEqual(attachedNames(name), [name]);
});

test('tên file không thoát được thư mục, không còn ký tự cấm của Windows', () => {
  const dirty = [
    '../../etc/passwd', '..\\..\\windows\\win.ini', '/tuyet/doi.pdf', 'C:\\temp\\x.docx', 'a/b\\c.pdf',
    'bao<gia>:"moi"|?*.pdf', '....//x.txt', 'dong\nmoi\u0000.pdf', '..', '.', '', '///',
  ];
  const safe = attachedNames(...dirty);
  assert.equal(safe.length, dirty.length, 'không được bỏ mất file nào');
  for (const name of safe) {
    assert.doesNotMatch(name, FORBIDDEN, JSON.stringify(name));
    assert.ok(name !== '' && name !== '.', `tên vô dụng: ${JSON.stringify(name)}`);
  }
  assert.equal(new Set(safe.map((n) => n.toLowerCase())).size, safe.length);
});

test('trùng tên thì thêm số trước đuôi, không phân biệt hoa thường', () => {
  assert.deepEqual(attachedNames('a.pdf', 'a.pdf'), ['a.pdf', 'a (2).pdf']);
  assert.deepEqual(attachedNames('Giá.pdf', 'GIÁ.PDF'), ['Giá.pdf', 'GIÁ (2).PDF']);
  assert.deepEqual(attachedNames('hs.v2.pdf', 'hs.v2.pdf'), ['hs.v2.pdf', 'hs.v2 (2).pdf']);
  assert.deepEqual(attachedNames('README', 'README'), ['README', 'README (2)']);
  assert.deepEqual(attachedNames('a.pdf', 'a.pdf', 'a.pdf'), ['a.pdf', 'a (2).pdf', 'a (3).pdf']);
});

test('tên sau khi đổi hoặc làm sạch vẫn không đè nhau, đúng dữ liệu', () => {
  const files = [file('a.pdf', '1'), file('a (2).pdf', '2'), file('a.pdf', '3'), file('a?.pdf', '4')];
  const entries = attached(files);
  assert.equal(new Set(entries.map((e) => e.name.toLowerCase())).size, 4);
  assert.deepEqual(entries.map((e) => text(e.data)).sort(), ['1', '2', '3', '4']);
});

test('packageName: mã gói bình thường giữ nguyên', () => {
  assert.equal(packageName('TBMT-2027-001'), 'ho-so-TBMT-2027-001.zip');
});

test('packageName: mã bẩn vẫn ra tên file an toàn', () => {
  for (const code of ['a/b\\c', '../../x', 'IB:01*?"<>|', 'mã\ngói', '']) {
    const name = packageName(code);
    assert.match(name, /^ho-so-.*\.zip$/s, JSON.stringify(code));
    assert.doesNotMatch(name, FORBIDDEN, JSON.stringify(name));
  }
});

test('tên dành riêng của Windows được đổi, tên chỉ giống một phần thì giữ', () => {
  const reserved = ['CON', 'prn.txt', 'Aux.tar.gz', 'nul', 'COM1.pdf', 'lpt9', 'con .txt', 'C:OM2'];
  assert.deepEqual(attachedNames(...reserved), reserved.map((n) => `_${n.replace(':', '')}`));
  const normal = ['CONTRACT.pdf', 'com10.txt', 'lpt0', 'hop-con.pdf', 'nul-1.doc'];
  assert.deepEqual(attachedNames(...normal), normal);
});

test('ký tự điều khiển và đảo chiều chữ bị bỏ khỏi tên', () => {
  assert.deepEqual(attachedNames('a\u007fb\u0085c\u202egnp.exe'), ['abcgnp.exe']);
});
