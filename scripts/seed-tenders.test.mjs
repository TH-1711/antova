import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { seedTenders } from './seed-tenders.mjs';

const KEY = 'khoa-nhap-chi-dung-trong-test-0123456789';
const SECRET = 'matkhau-bi-mat';

const raw = (n, over = {}) => ({
  tender_id: `IB${String(n).padStart(10, '0')}`, title: `Gói ${n}`, buyer: 'Bệnh viện A', field: 'khac',
  province: 'An Giang', price_vnd: 1000 + n, deadline: '2027-01-12T09:00:00+07:00',
  fetched_at: '2027-01-01T20:00:00+07:00', ...over,
});

function folder(t, files) {
  const dir = mkdtempSync(join(tmpdir(), 'antova-seed-'));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  for (const [name, content] of Object.entries(files)) {
    writeFileSync(join(dir, name), typeof content === 'string' ? content : JSON.stringify(content));
  }
  return dir;
}
const many = (count) => Object.fromEntries(Array.from({ length: count }, (_, i) => [`${i}.json`, raw(i)]));

const answer = (status, data) => ({ ok: status < 300, status, json: async () => ({ data }) });

/** Backend giả: nhớ mã đã nhận để đếm created, updated như API thật. */
function fakeBackend() {
  const store = new Set();
  const calls = [];
  const fetch = async (url, options) => {
    const { tenders } = JSON.parse(options.body);
    calls.push({ url: String(url), options, tenders });
    const created = tenders.filter((x) => !store.has(x.code)).length;
    tenders.forEach((x) => store.add(x.code));
    return answer(200, { created, updated: tenders.length - created });
  };
  return { fetch, calls, store };
}

function seed(dir, over = {}) {
  const backend = fakeBackend();
  return seedTenders({ dir, env: { ANTOVA_IMPORT_KEY: KEY }, fetch: backend.fetch, log: () => {}, ...over });
}

/** Chạy tới khi ném lỗi. Trả lỗi, số lần đã gọi fetch và mọi thứ đã in. */
async function failure(t, over = {}) {
  const backend = fakeBackend();
  const lines = [];
  const dir = over.dir ?? folder(t, many(1));
  const error = await seed(dir, { fetch: backend.fetch, log: (line) => lines.push(line), ...over })
    .then(() => assert.fail('phải ném lỗi'), (e) => e);
  assert.match(error.message, /[À-ỹ]/, 'message phải là tiếng Việt');
  return { error, calls: backend.calls.length, output: `${error.message}\n${lines.join('\n')}` };
}

test('gửi đúng địa chỉ, header, thân và trả số đếm', async (t) => {
  const backend = fakeBackend();
  const dir = folder(t, { ...many(3), 'sai.json': raw(9, { price_vnd: 0 }), 'ghi-chu.txt': 'bỏ qua' });
  mkdirSync(join(dir, 'files'));
  writeFileSync(join(dir, 'files', 'con.json'), JSON.stringify(raw(50)));
  const result = await seed(dir, { fetch: backend.fetch });

  const [call] = backend.calls;
  assert.equal(backend.calls.length, 1);
  assert.equal(call.url, 'http://127.0.0.1:8085/api/v1/tender-imports');
  assert.equal(call.options.method, 'POST');
  const headers = new Headers(call.options.headers);
  assert.equal(headers.get('x-import-key'), KEY);
  assert.match(headers.get('content-type'), /application\/json/);
  assert.deepEqual(call.tenders.map((x) => x.code).sort(), [0, 1, 2].map((n) => raw(n).tender_id));
  assert.deepEqual(
    { ...result, rejected: result.rejected.map((r) => r.code) },
    { files: 4, sent: 3, created: 3, updated: 0, rejected: [raw(9).tender_id] },
  );
});

test('chia lô tối đa 200 gói và chạy lại không sinh dòng thứ hai', async (t) => {
  const backend = fakeBackend();
  const dir = folder(t, many(450));
  const first = await seed(dir, { fetch: backend.fetch });
  assert.ok(backend.calls.length >= 3);
  assert.ok(backend.calls.every((c) => c.tenders.length >= 1 && c.tenders.length <= 200));
  assert.deepEqual([first.sent, first.created, first.updated], [450, 450, 0]);

  const second = await seed(dir, { fetch: backend.fetch });
  assert.deepEqual([second.sent, second.created, second.updated], [450, 0, 450]);
  assert.equal(backend.store.size, 450);
});

test('hai file cùng mã chỉ gửi một gói', async (t) => {
  const dir = folder(t, { 'a.json': raw(1), 'b.json': raw(1, { tender_id: ' ib0000000001 ' }) });
  const result = await seed(dir);
  assert.deepEqual([result.files, result.sent, result.created], [2, 1, 1]);
});

test('file JSON hỏng vào rejected kèm tên file, file khác vẫn gửi', async (t) => {
  const result = await seed(folder(t, { ...many(2), 'hong-nang.json': '{"tender_id": ' }));
  assert.equal(result.sent, 2);
  assert.equal(result.rejected.length, 1);
  assert.match(result.rejected[0].reason, /hong-nang\.json/);
});

test('khóa thiếu hoặc ngắn hơn 32 byte thì không gọi backend', async (t) => {
  for (const key of [undefined, '', 'k'.repeat(31)]) {
    const { calls, output } = await failure(t, { env: { ANTOVA_IMPORT_KEY: key } });
    assert.equal(calls, 0);
    assert.match(output, /ANTOVA_IMPORT_KEY/);
    if (key) assert.ok(!output.includes(key));
  }
  const result = await seed(folder(t, many(1)), { env: { ANTOVA_IMPORT_KEY: 'k'.repeat(32) } });
  assert.equal(result.sent, 1);
});

test('thư mục không có, rỗng hoặc không còn gói hợp lệ thì lỗi', async (t) => {
  const dirs = [
    join(folder(t, {}), 'khong-ton-tai'),
    folder(t, {}),
    folder(t, { 'ghi-chu.txt': 'x' }),
    folder(t, { 'sai.json': raw(1, { title: '' }), 'hong.json': '{' }),
  ];
  for (const dir of dirs) assert.equal((await failure(t, { dir })).calls, 0, dir);
});

const env = (name, url) => ({ ANTOVA_IMPORT_KEY: KEY, [name]: url });

const REMOTE = [
  [`jdbc:postgresql://ep-abc.aws.neon.tech/antova?user=antova&password=${SECRET}`, 'ep-abc.aws.neon.tech'],
  [`postgresql://antova:${SECRET}@db.example.com:5432/antova`, 'db.example.com'],
  [`jdbc:postgresql://localhost:${SECRET}@10.0.0.5:5432/antova`, '10.0.0.5'],
  [`jdbc:postgresql://localhost.example.com/antova?password=${SECRET}`, 'localhost.example.com'],
];

test('database ở máy khác mà thiếu --db-chung thì chặn trước khi gửi, không lộ mật khẩu', async (t) => {
  for (const name of ['ANTOVA_NEON_DB_URL', 'SPRING_DATASOURCE_URL']) {
    for (const [url, host] of REMOTE) {
      const { calls, output } = await failure(t, { env: env(name, url) });
      assert.equal(calls, 0);
      assert.ok(output.includes(host), `thiếu tên host ${host}: ${output}`);
      assert.match(output, /--db-chung/);
      assert.ok(!output.includes(SECRET), 'lộ mật khẩu');
    }
  }
});

test('URL không đọc được host cũng coi là máy khác', async (t) => {
  for (const url of [`khong-doc-duoc:${SECRET}`, 'jdbc:postgresql:antova', `//??${SECRET}`]) {
    const { calls, output } = await failure(t, { env: env('ANTOVA_NEON_DB_URL', url) });
    assert.equal(calls, 0, url);
    assert.match(output, /--db-chung/);
    assert.ok(!output.includes(SECRET), 'lộ mật khẩu');
  }
});

test('tham số host, PGHOST đè host trong URL thì cũng chặn', async (t) => {
  // pgjdbc lấy host trong tham số, nên URL trông như localhost vẫn nối sang máy khác.
  for (const param of ['host', 'PGHOST']) {
    const url = `jdbc:postgresql://localhost/antova?${param}=db.example.com`;
    const { calls, output } = await failure(t, { env: env('ANTOVA_NEON_DB_URL', url) });
    assert.equal(calls, 0, url);
    assert.match(output, /--db-chung/);
  }
});

test('database trên máy này, biến để trống hoặc có --db-chung thì được gửi', async (t) => {
  const dir = folder(t, many(1));
  const local = [
    '', 'jdbc:postgresql://localhost:5434/antova', 'jdbc:postgresql://127.0.0.1/antova',
    'jdbc:postgresql://[::1]:5432/antova', `postgresql://antova:${SECRET}@localhost/antova`,
  ];
  for (const url of local) {
    for (const name of ['ANTOVA_NEON_DB_URL', 'SPRING_DATASOURCE_URL']) {
      assert.equal((await seed(dir, { env: env(name, url) })).sent, 1, `${name}=${url}`);
    }
  }
  const remote = env('ANTOVA_NEON_DB_URL', REMOTE[0][0]);
  assert.equal((await seed(dir, { env: remote, sharedDb: true })).sent, 1);
});

test('local=true bỏ qua biến Neon nhưng vẫn kiểm SPRING_DATASOURCE_URL', async (t) => {
  const result = await seed(folder(t, many(1)), { env: env('ANTOVA_NEON_DB_URL', REMOTE[0][0]), local: true });
  assert.equal(result.sent, 1);
  const { calls } = await failure(t, { env: env('SPRING_DATASOURCE_URL', REMOTE[0][0]), local: true });
  assert.equal(calls, 0);
});

test('backend trả lỗi thì ném kèm status, không in khóa', async (t) => {
  for (const status of [400, 401, 500]) {
    const { output } = await failure(t, { fetch: async () => answer(status) });
    assert.match(output, new RegExp(String(status)));
    assert.ok(!output.includes(KEY), 'lộ khóa');
  }
});

test('backend chưa chạy thì lỗi nhắc npm run dev', async (t) => {
  const fetch = async () => { throw new TypeError('fetch failed'); };
  const { output } = await failure(t, { fetch });
  assert.match(output, /npm run dev/);
  assert.ok(!output.includes(KEY), 'lộ khóa');
});

test('chạy thành công cũng không in khóa', async (t) => {
  const lines = [];
  await seed(folder(t, many(2)), { log: (line) => lines.push(line) });
  assert.ok(!lines.join('\n').includes(KEY));
});

// Tiến trình con luôn bị thay fetch: lỡ có gọi backend thì thoát mã 9, không nạp gì thật.
const NO_FETCH = 'data:text/javascript,globalThis.fetch=()=>process.exit(9)';
const node = (...args) => spawnSync(process.execPath, ['--import', NO_FETCH, ...args], {
  encoding: 'utf8', timeout: 30_000, env: { ...process.env, ANTOVA_IMPORT_KEY: KEY },
});

test('import module thì không chạy gì', () => {
  const url = new URL('./seed-tenders.mjs', import.meta.url).href;
  const code = `await import(${JSON.stringify(url)}); console.log('XONG')`;
  const { status, stdout } = node('--input-type=module', '-e', code);
  assert.deepEqual([status, stdout.trim()], [0, 'XONG']);
});

test('gọi trực tiếp thì chạy và đọc --dir', (t) => {
  const script = fileURLToPath(new URL('./seed-tenders.mjs', import.meta.url));
  const missing = join(folder(t, {}), 'khong-ton-tai');
  const { status, stdout, stderr } = node(script, '--dir', missing, '--db-chung');
  assert.ok(status !== 0 && status !== 9, `mã thoát ${status}`);
  assert.match(`${stdout}${stderr}`, /[Tt]hư mục/);
});
