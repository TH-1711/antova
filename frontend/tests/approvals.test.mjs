// M2-21: lượt duyệt chạy thử lưu trên trình duyệt (lib/approvals.ts).
import test from 'node:test';
import assert from 'node:assert/strict';
import { approvalsApi, createApprovalsApi } from '../src/lib/approvals.ts';
import { memoryStore } from './helpers/fixtures.mjs';

const apiOn = (store) => createApprovalsApi(() => store);
const fail = () => {
  throw new Error('QuotaExceededError');
};
const vietnameseError = (error) => {
  assert.ok(error instanceof Error);
  assert.match(error.message, /[À-ỹ]/);
  return true;
};

/** Sửa tại chỗ mọi lượt duyệt đã ghi, không cần biết tên khóa hay cách gom theo bid. */
function tamper(store, change) {
  const walk = (node) => {
    if (node === null || typeof node !== 'object') return;
    if ('fingerprint' in node) change(node);
    else Object.values(node).forEach(walk);
  };
  for (const [key, raw] of store.map) {
    const value = JSON.parse(raw);
    walk(value);
    store.map.set(key, JSON.stringify(value));
  }
}

test('chưa duyệt gì thì list trả {}', async () => {
  const pending = apiOn(memoryStore()).list('bid-1');
  assert.ok(pending instanceof Promise);
  assert.deepEqual(await pending, {});
});

test('approve trả toàn bộ approvals của bid và còn lại sau khi mở lại trang', async () => {
  const store = memoryStore();
  await apiOn(store).approve('bid-1', 2, 'p2');
  const all = await apiOn(store).approve('bid-1', 4, 'p4');
  assert.deepEqual(Object.keys(all).sort(), ['2', '4']);
  assert.deepEqual([all[2].gate, all[2].fingerprint, all[4].gate, all[4].fingerprint], [2, 'p2', 4, 'p4']);
  assert.ok(!Number.isNaN(Date.parse(all[4].approvedAt)), 'approvedAt phải đọc được thành ngày');
  assert.deepEqual(await apiOn(store).list('bid-1'), all);
});

test('duyệt lại cùng cổng thì ghi đè', async () => {
  const api = apiOn(memoryStore());
  await api.approve('bid-1', 2, 'cũ');
  const all = await api.approve('bid-1', 2, 'mới');
  assert.equal(all[2].fingerprint, 'mới');
  assert.deepEqual(Object.keys(all), ['2']);
});

// Cổng 2 hết hiệu lực rồi duyệt lại không được làm khóa cũ sống lại.
test('duyệt lại cổng 2 thì bỏ lượt khóa cổng 4', async () => {
  const api = apiOn(memoryStore());
  await api.approve('bid-1', 2, 'kế hoạch cũ');
  await api.approve('bid-1', 4, 'p4');
  assert.deepEqual(Object.keys(await api.approve('bid-1', 2, 'kế hoạch mới')), ['2']);
});

test('dữ liệu tách theo bid', async () => {
  const api = apiOn(memoryStore());
  await api.approve('bid-1', 2, 'a');
  await api.approve('bid-2', 2, 'b');
  await api.revoke('bid-2', 2);
  assert.equal((await api.list('bid-1'))[2].fingerprint, 'a');
  assert.deepEqual(await api.list('bid-2'), {});
  assert.deepEqual(await api.list('bid-3'), {});
});

test('revoke chỉ bỏ đúng cổng, cổng chưa duyệt cũng không lỗi', async () => {
  const api = apiOn(memoryStore());
  assert.deepEqual(await api.revoke('bid-1', 4), {});
  await api.approve('bid-1', 2, 'p2');
  await api.approve('bid-1', 4, 'p4');
  const left = await api.revoke('bid-1', 4);
  assert.deepEqual(Object.keys(left), ['2']);
  assert.deepEqual(await api.list('bid-1'), left);
});

test('JSON hỏng hoặc sai hình dạng: list trả {}', async () => {
  for (const raw of ['{', 'không phải json', '', 'null', 'undefined', '42', '"chuỗi"', '[]', 'true']) {
    const api = apiOn({ getItem: () => raw, setItem() {} });
    assert.deepEqual(await api.list('bid-1'), {}, `dữ liệu: ${raw}`);
  }
});

test('lượt duyệt thiếu trường hoặc sai kiểu thì không được tính', async () => {
  const changes = {
    'fingerprint là số': (a) => (a.fingerprint = 1),
    'thiếu approvedAt': (a) => delete a.approvedAt,
    'gate lạ': (a) => (a.gate = 9),
  };
  for (const [label, change] of Object.entries(changes)) {
    const store = memoryStore();
    await apiOn(store).approve('bid-1', 4, 'p4');
    tamper(store, change);
    assert.deepEqual(await apiOn(store).list('bid-1'), {}, label);
  }
});

test('dữ liệu hỏng vẫn duyệt lại được', async () => {
  const store = memoryStore();
  const api = apiOn(store);
  await api.approve('bid-1', 2, 'p');
  for (const key of store.map.keys()) store.map.set(key, '{hỏng');
  await api.approve('bid-1', 4, 'p4');
  assert.equal((await api.list('bid-1'))[4].fingerprint, 'p4');
});

test('đọc ném lỗi hoặc trình duyệt chặn kho: list trả {}', async () => {
  assert.deepEqual(await apiOn({ getItem: fail, setItem() {} }).list('bid-1'), {});
  assert.deepEqual(await createApprovalsApi(fail).list('bid-1'), {});
});

test('ghi lỗi: approve và revoke reject bằng lời tiếng Việt', async () => {
  const store = memoryStore();
  await apiOn(store).approve('bid-1', 4, 'p4');
  const full = apiOn({ getItem: store.getItem, setItem: fail });
  await assert.rejects(full.approve('bid-1', 2, 'p2'), vietnameseError);
  await assert.rejects(full.revoke('bid-1', 4), vietnameseError);
  await assert.rejects(createApprovalsApi(fail).approve('bid-1', 2, 'p2'), vietnameseError);
  assert.deepEqual(Object.keys(await apiOn(store).list('bid-1')), ['4']);
});

test('approvalsApi dùng window.localStorage, chỉ chạm tới khi được gọi', async () => {
  // Node không có window: nạp module không lỗi, đọc thì coi như kho bị chặn.
  assert.deepEqual(await approvalsApi.list('bid-1'), {});
  const store = memoryStore();
  globalThis.window = { localStorage: store };
  try {
    await approvalsApi.approve('bid-1', 2, 'p2');
    assert.equal(store.map.size > 0, true);
    assert.equal((await approvalsApi.list('bid-1'))[2].fingerprint, 'p2');
  } finally {
    delete globalThis.window;
  }
});
