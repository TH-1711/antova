// M1-13: hợp đồng của screens/tender-list/earlyAlertParams.ts (pageFrom, sourceLinkOf).
// Chạy trong frontend/: node --test tests/earlyAlertParams.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const target = '../src/screens/tender-list/earlyAlertParams.ts';
const { pageFrom, sourceLinkOf } = await import(target);

const show = (v) => JSON.stringify(v);
const pages = (cases) => {
  for (const [input, expected] of cases) {
    assert.equal(pageFrom(input), expected, `pageFrom(${show(input)})`);
  }
};
const rejected = (inputs) => {
  for (const input of inputs) {
    assert.equal(sourceLinkOf(input), null, `sourceLinkOf(${show(input)})`);
  }
};

test('params.ts không import gì', () => {
  const source = readFileSync(new URL(target, import.meta.url), 'utf8');
  assert.doesNotMatch(source, /^\s*import\b|\bimport\s*\(|\brequire\s*\(|^\s*export\b[^;]*\bfrom\b/m);
});

test('pageFrom: số nguyên trong khoảng, gồm hai mốc', () => {
  pages([['1', 1], ['2', 2], ['99', 99], ['99999', 99999], ['100000', 100000]]);
});

test('pageFrom: không có tham số hoặc rỗng thì 1', () => {
  pages([[null, 1], ['', 1]]);
});

test('pageFrom: 0, số âm, vượt mốc thì 1', () => {
  pages([
    ['0', 1], ['-0', 1], ['-1', 1], ['-100', 1], ['000', 1],
    ['100001', 1], ['999999999', 1], ['9007199254740993', 1], ['9'.repeat(400), 1],
  ]);
});

test('pageFrom: số lẻ, số mũ, cơ số khác, Infinity, NaN thì 1', () => {
  pages([
    ['1.5', 1], ['2.0', 1], ['2.', 1], ['.5', 1], ['2,5', 1], ['1e9', 1], ['1e3', 1], ['2E1', 1],
    ['0x10', 1], ['0b11', 1], ['0o7', 1], ['1_000', 1], ['Infinity', 1], ['NaN', 1],
  ]);
});

test('pageFrom: chữ, dấu cộng, khoảng trắng, chữ số không phải ASCII thì 1', () => {
  pages([
    ['abc', 1], ['2abc', 1], ['abc2', 1], ['+2', 1], [' 2', 1], ['2 ', 1], ['   ', 1],
    ['2\n', 1], ['\n2', 1], ['2\n3', 1], ['２', 1], ['٢', 1],
  ]);
});

test('pageFrom: toàn chữ số có số 0 đứng đầu vẫn đọc theo hệ 10', () => {
  pages([['007', 7], ['010', 10], ['0100000', 100000]]);
});

test('sourceLinkOf: http và https giữ nguyên URL gốc', () => {
  for (const url of [
    'http://example.com',
    'https://muasamcong.mpi.gov.vn/web/guest/contractor-selection?id=KH-1&p=a%20b#chi-tiet',
    'https://example.com:8443/a/b',
    'HTTPS://EXAMPLE.COM/Ke-Hoach',
    'Http://example.com/x',
    'https://example.com/kế-hoạch?q=đấu thầu',
    'http://127.0.0.1:9005/x',
    `https://example.com/${'a'.repeat(900)}`,
  ]) {
    assert.equal(sourceLinkOf(url), url, `sourceLinkOf(${show(url)})`);
  }
});

test('sourceLinkOf: null và chuỗi rỗng hoặc toàn khoảng trắng', () => {
  rejected([null, '', ' ', '   ', '\t\n']);
});

test('sourceLinkOf: scheme chạy mã hoặc nhúng dữ liệu, kể cả ngụy trang', () => {
  rejected([
    'javascript:alert(1)', 'JavaScript:alert(1)', ' javascript:alert(1)', '\tjavascript:alert(1)',
    'java\tscript:alert(1)', 'java\nscript:alert(1)', '\u0001javascript:alert(1)',
    'javascript://example.com/%0Aalert(1)', 'javascript:"https://example.com"',
    'data:text/html,<script>alert(1)</script>', 'DATA:text/html;base64,PHA+', 'vbscript:msgbox(1)',
  ]);
});

test('sourceLinkOf: scheme khác http và https', () => {
  rejected([
    'ftp://example.com/a', 'file:///C:/Windows/win.ini', 'mailto:a@example.com', 'tel:0900000000',
    'blob:https://example.com/123', 'ws://example.com', 'httpx://example.com', 'about:blank',
  ]);
});

test('sourceLinkOf: đường dẫn tương đối hoặc thiếu scheme', () => {
  rejected([
    '/ke-hoach/1', 'ke-hoach/1', './a', '../a', '?page=2', '#muc', '//example.com/a',
    '\\\\example.com\\a', 'example.com', 'www.example.com/a', 'example.com:443/a', 'Không có nguồn',
  ]);
});

test('sourceLinkOf: URL hỏng', () => {
  rejected(['http://', 'https://', 'https://?q=1', 'https://a b.com', 'https://[::1', 'http://example.com:99999']);
});

test('sourceLinkOf: đã trả về thì trình duyệt không được hiểu là đường dẫn tương đối', () => {
  // "http:abc" phân tích một mình ra http://abc/, nhưng đặt vào href trên trang http lại là đường dẫn tương đối.
  const inputs = ['http:example.com', 'https:example.com', 'http:/ke-hoach', 'https:/ke-hoach', 'https:ke-hoach/1',
    'http:?a=1', 'https:#x', ' https://example.com/a ', 'https:\\\\example.com\\a', 'https:///example.com'];
  for (const input of inputs) {
    const link = sourceLinkOf(input);
    if (link === null) continue;
    const alone = new URL(link).href;
    for (const base of ['http://127.0.0.1:9005/bao-som', 'https://antova.example/bao-som']) {
      assert.equal(new URL(link, base).href, alone, `sourceLinkOf(${show(input)}) trên trang ${base}`);
    }
  }
});

test('sourceLinkOf: chạy được khi trình duyệt không có URL.canParse', (t) => {
  const real = URL.canParse;
  URL.canParse = undefined;
  t.after(() => { URL.canParse = real; });
  assert.equal(sourceLinkOf('https://example.com'), 'https://example.com');
});
