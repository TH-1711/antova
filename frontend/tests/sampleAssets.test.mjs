// REL-02: 5 file mẫu chép nguyên văn, HSMT tách đúng trang, và khi nào hiện khối hướng dẫn.
import test from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { FILE_NAMES } from './helpers/sampleServer.mjs';

// SHA-256 của file gốc trong thư mục ho-so-mau-demo, sau khi đổi CRLF thành LF (git trên Windows đổi dòng).
const ORIGINALS = {
  '0-HSMT_IB2500123582.txt': 'c9e08c0b110f2ac07e160f7f85aab97c79a86812a3d34249bf1523d1e4455a18',
  '1-don_du_thau.txt': '67de3ac62fb3eb070fe42706c8d31c8e34deed7e656f63e724549919481c0f1e',
  '2-hop_dong_tuong_tu.txt': 'e731820f7b6e6eb50984e74474aab92247609eb6fb2c593641a6dfe301d8b156',
  '3-dang_ky_doanh_nghiep.txt': '8a10d90a38fabebec8f998d1c85476d848ddb5d864f366d003045e7f359cc420',
  '4-de_xuat_ky_thuat.txt': '39e98ae3dd64ec7209e06401c75144ca007672600d6694af05411e83d8a4db56',
};

const asset = (name) =>
  readFileSync(new URL(`../src/assets/sample/${name}`, import.meta.url), 'utf8').replaceAll('\r\n', '\n');

test('5 file mẫu chép nguyên văn', () => {
  for (const [name, hash] of Object.entries(ORIGINALS)) {
    assert.equal(createHash('sha256').update(asset(name)).digest('hex'), hash, name);
  }
});

// toPagedText phải chuyển từ screens/tender-detail sang lib/, vì lib không được import screens.
test('HSMT mẫu tách trang để câu trích nằm đúng trang 23 và 51', async () => {
  const { toPagedText } = await import('../src/lib/pagedText.ts');
  const pages = toPagedText(asset('0-HSMT_IB2500123582.txt')).split('\f');
  assert.ok(pages[22].includes('Dữ liệu minh họa cho gói IB2500123582'), 'trang 23');
  assert.ok(pages[50].includes('Có quy mô (giá trị) tối thiểu: 900.000.000 VND'), 'trang 51');
});

const bid = (code, dossierLocked = false) => ({ id: code, dossierLocked, tender: { code } });
const files = (names) => names.map((fileName) => ({ fileName }));

async function guide(bids, sampleFiles) {
  const { shouldShowGuide } = await import('../src/lib/sampleRun.ts');
  return shouldShowGuide(bids, sampleFiles);
}

test('hướng dẫn: hiện khi công ty chưa theo gói nào', async () => {
  assert.equal(await guide([], undefined), true);
});

test('hướng dẫn: ẩn khi chỉ theo gói khác', async () => {
  assert.equal(await guide([bid('IB2500123456')], undefined), false);
});

test('hướng dẫn: gói mẫu nạp dở thì còn hiện, đủ file thì ẩn', async () => {
  const bids = [bid('IB2500123456'), bid('IB2500123582')];
  assert.equal(await guide(bids, files([])), true);
  assert.equal(await guide(bids, files(FILE_NAMES.slice(0, 3))), true);
  assert.equal(await guide(bids, files(FILE_NAMES)), false);
  assert.equal(await guide(bids, files([...FILE_NAMES, 'khac.pdf'])), false);
});

test('hướng dẫn: chưa tải xong danh sách file, hoặc hồ sơ mẫu đã khóa, thì ẩn', async () => {
  assert.equal(await guide([bid('IB2500123582')], undefined), false);
  assert.equal(await guide([bid('IB2500123582', true)], files([])), false);
});
