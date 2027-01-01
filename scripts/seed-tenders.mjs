// Nạp gói thầu trong data/raw vào backend đang chạy, qua API nhập. Chạy lại chỉ cập nhật theo mã.
// node scripts/seed-tenders.mjs [--dir <thư mục>] [--local] [--db-chung]
// Chỉ dùng --local khi backend đang chạy bằng npm run dev:local: lệnh này không biết backend nối database nào.
import { readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';
import { at, readEnv } from './lib.mjs';
import { cleanTenders } from './tenders/clean.mjs';
import { checkDatabase } from './tenders/guard.mjs';

const API = 'http://127.0.0.1:8085/api/v1/tender-imports';
const BATCH = 200;

function requireKey(key) {
  if (Buffer.byteLength(key ?? '') >= 32) {
    // Header HTTP không chở được ký tự khác, fetch sẽ lỗi trông như backend chưa chạy.
    if (/^[\x20-\x7E]+$/.test(key)) return key;
    throw new Error('ANTOVA_IMPORT_KEY có ký tự ngoài ASCII in được (chữ có dấu, tab...). Tạo khóa khác trong .env.');
  }
  throw new Error(
    'Thiếu ANTOVA_IMPORT_KEY hoặc khóa ngắn hơn 32 byte. Thêm vào .env rồi khởi động lại npm run dev. '
    + 'Tạo khóa: node -p "require(\'node:crypto\').randomBytes(32).toString(\'base64url\')"',
  );
}

function listJson(dir) {
  try {
    return readdirSync(dir, { withFileTypes: true })
      .filter((entry) => entry.isFile() && entry.name.endsWith('.json'))
      .map((entry) => entry.name)
      .sort();
  } catch {
    throw new Error(`Không đọc được thư mục ${dir}.`);
  }
}

function readFolder(dir) {
  const names = listJson(dir);
  if (!names.length) throw new Error(`Thư mục ${dir} không có file .json nào.`);
  const records = [];
  const broken = [];
  for (const name of names) {
    try {
      records.push(JSON.parse(readFileSync(join(dir, name), 'utf8').replace(/^\uFEFF/, '')));
    } catch {
      broken.push({ code: '', reason: `Không đọc được JSON trong file ${name}.` });
    }
  }
  return { files: names.length, records, broken };
}

async function post(fetch, key, tenders) {
  let response;
  try {
    response = await fetch(API, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Import-Key': key },
      body: JSON.stringify({ tenders }),
    });
  } catch {
    throw new Error(`Không gọi được backend tại ${API}. Chạy npm run dev trước.`);
  }
  if (!response.ok) {
    const hint = response.status === 401 ? ' Khóa khác với khóa backend đang dùng, khởi động lại npm run dev.' : '';
    throw new Error(`Backend từ chối lô gói thầu (HTTP ${response.status}).${hint}`);
  }
  const body = await response.json().catch(() => null);
  if (!body?.data) throw new Error(`Backend trả về dữ liệu không đúng (HTTP ${response.status}).`);
  return body.data;
}

async function sendAll(fetch, key, tenders, log) {
  const total = { created: 0, updated: 0 };
  for (let from = 0; from < tenders.length; from += BATCH) {
    const batch = tenders.slice(from, from + BATCH);
    const { created, updated } = await post(fetch, key, batch);
    total.created += created;
    total.updated += updated;
    log(`[antova] Đã gửi ${from + batch.length}/${tenders.length} gói.`);
  }
  return total;
}

export async function seedTenders({ dir, env, local, sharedDb, fetch = globalThis.fetch, log = console.log }) {
  const key = requireKey(env.ANTOVA_IMPORT_KEY);
  checkDatabase(env, { local, sharedDb, log });
  const { files, records, broken } = readFolder(dir);
  const { tenders, rejected: invalid } = cleanTenders(records);
  const rejected = [...broken, ...invalid];
  for (const { code, reason } of rejected) log(`[antova] Loại ${code || '(không có mã)'}: ${reason}`);
  const duplicates = records.length - tenders.length - invalid.length;
  if (duplicates > 0) log(`[antova] Bỏ ${duplicates} bản trùng mã.`);
  if (!tenders.length) throw new Error(`Không còn gói hợp lệ nào trong thư mục ${dir}.`);
  const counts = await sendAll(fetch, key, tenders, log);
  return { files, sent: tenders.length, ...counts, rejected };
}

async function main() {
  const { values } = parseArgs({
    options: { dir: { type: 'string' }, local: { type: 'boolean' }, 'db-chung': { type: 'boolean' } },
  });
  const result = await seedTenders({
    dir: values.dir ? resolve(values.dir) : at('data', 'raw'),
    env: { ...readEnv(), ...process.env },
    local: values.local,
    sharedDb: values['db-chung'],
  });
  console.log(
    `[antova] Xong: ${result.files} file, gửi ${result.sent} gói, thêm mới ${result.created}, `
    + `cập nhật ${result.updated}, loại ${result.rejected.length}.`,
  );
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  // Không dùng process.exit: thoát ngay sau fetch trên Windows có thể làm Node báo lỗi nội bộ.
  main().catch((error) => {
    console.error(`\n[antova] ${error.message}\n`);
    process.exitCode = 1;
  });
}
