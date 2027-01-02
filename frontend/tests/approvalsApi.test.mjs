// M2-21: các hàm gọi API duyệt, khóa và tải (lib/approvalsApi.ts), với fetch giả.
import test, { afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { registerHooks } from 'node:module';

// Node không hiểu alias "@/" và import không đuôi của Vite, nên tự phân giải cho mã trong src.
const SRC = new URL('../src/', import.meta.url);
registerHooks({
  resolve(specifier, context, next) {
    if (specifier.startsWith('@/')) return next(new URL(`${specifier.slice(2)}.ts`, SRC).href, context);
    const bare = /^\.\.?\//.test(specifier) && !/\.\w+$/.test(specifier);
    return next(bare && context.parentURL?.startsWith(SRC.href) ? `${specifier}.ts` : specifier, context);
  },
});
const { approvalsApi } = await import('../src/lib/approvalsApi.ts');

const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

/** Thay fetch bằng hàm trả sẵn một response, và ghi lại lời gọi. */
function answer(respond) {
  const calls = [];
  globalThis.fetch = async (url, init) => {
    calls.push({ url, method: init.method, signal: init.signal, body: init.body && JSON.parse(init.body) });
    return respond();
  };
  return calls;
}

const data = (value, status = 200) => () => Response.json({ data: value }, { status });
const refused = (code, message, status = 409) => () => Response.json({ error: { code, message } }, { status });
const { signal } = new AbortController();

const CALLS = [
  ['list', ['bid-1', signal], 'GET', '/api/v1/approvals?bidId=bid-1', undefined],
  ['approve', ['bid-1', 2], 'POST', '/api/v1/approvals', { bidId: 'bid-1', gate: 2 }],
  ['approve', ['bid-1', 4], 'POST', '/api/v1/approvals', { bidId: 'bid-1', gate: 4 }],
  ['locks', ['bid-1', signal], 'GET', '/api/v1/bids/bid-1/locks', undefined],
  ['lock', ['bid-1'], 'POST', '/api/v1/bids/bid-1/locks', undefined],
  ['unlock', ['bid-1', 'l1', 'Sửa giá'], 'PATCH', '/api/v1/bids/bid-1/locks/l1', { reason: 'Sửa giá' }],
];

test('mỗi hàm gọi đúng đường dẫn, phương thức, body và bỏ vỏ data', async () => {
  for (const [name, args, method, url, body] of CALLS) {
    const calls = answer(data({ name }));
    assert.deepEqual(await approvalsApi[name](...args), { name }, name);
    assert.equal(calls.length, 1, name);
    assert.deepEqual([calls[0].method, calls[0].url, calls[0].body], [method, url, body], name);
    if (args.includes(signal)) assert.equal(calls[0].signal, signal, name);
  }
});

test('archive trả nội dung nhị phân của zip', async () => {
  const zip = Uint8Array.from([0x50, 0x4b, 3, 4]);
  const calls = answer(() => new Response(zip, { headers: { 'Content-Type': 'application/zip' } }));
  const blob = await approvalsApi.archive('bid-1');
  assert.deepEqual(new Uint8Array(await blob.arrayBuffer()), zip);
  assert.deepEqual([calls[0].method, calls[0].url], ['GET', '/api/v1/bids/bid-1/archive']);
});

test('lỗi giữ nguyên mã và lời của máy chủ', async () => {
  const cases = [
    ['lock', ['bid-1'], 'approval_required', 'Hồ sơ chưa được duyệt cuối.', 409],
    ['archive', ['bid-1'], 'dossier_not_locked', 'Khóa hồ sơ rồi mới tải được bộ hồ sơ.', 409],
    ['archive', ['bid-1'], 'archive_mismatch', 'Nội dung hồ sơ không còn khớp mã băm lúc khóa.', 409],
    ['approve', ['bid-1', 4], 'forbidden', 'Chỉ quản trị viên của công ty làm được việc này.', 403],
    ['unlock', ['bid-1', 'l1', ''], 'validation_error', 'Thông tin nhập chưa hợp lệ.', 400],
  ];
  for (const [name, args, code, message, status] of cases) {
    answer(refused(code, message, status));
    await assert.rejects(approvalsApi[name](...args), { code, message }, `${name} ${code}`);
  }
});

test('mất mạng thì báo lỗi network', async () => {
  answer(() => {
    throw new TypeError('fetch failed');
  });
  await assert.rejects(approvalsApi.lock('bid-1'), { code: 'network' });
  await assert.rejects(approvalsApi.archive('bid-1'), { code: 'network' });
});
