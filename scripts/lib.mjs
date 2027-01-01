import { spawn, spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { existsSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { delimiter, dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
export const at = (...parts) => join(ROOT, ...parts);
const WIN = process.platform === 'win32';
const ENV_FILE = at('.env');

export function fail(message) {
  console.error(`\n[antova] ${message}\n`);
  process.exit(1);
}

export function readEnv() {
  if (!existsSync(ENV_FILE)) return {};
  return Object.fromEntries(
    readFileSync(ENV_FILE, 'utf8').split(/\r?\n/)
      .filter((line) => /^\w+=/.test(line))
      .map((line) => [line.slice(0, line.indexOf('=')), line.slice(line.indexOf('=') + 1).trim()]),
  );
}

export function createEnv() {
  if (existsSync(ENV_FILE)) return;
  writeFileSync(ENV_FILE, [
    '# Bí mật của riêng máy này, không commit.',
    `ANTOVA_JWT_SECRET=${randomBytes(48).toString('base64url')}`,
    `ANTOVA_DB_PASSWORD=${randomBytes(18).toString('base64url')}`,
    '# Khóa cho lệnh npm run seed:tenders và cụm dữ liệu. Để trống thì API nhập gói thầu đóng.',
    `ANTOVA_IMPORT_KEY=${randomBytes(32).toString('base64url')}`,
    '# mock: AI trả dữ liệu mẫu. api: gọi Claude thật, cần khóa bên dưới.',
    'ANTOVA_AI_MODE=mock',
    'ANTOVA_LLM_API_KEY=',
    '# Thư mục JDK 21. Để trống thì script tự tìm.',
    'ANTOVA_JAVA_HOME=',
    '',
  ].join('\n'));
  console.log('[antova] Đã tạo .env');
}

const majorOf = (home) => {
  try {
    return readFileSync(join(home, 'release'), 'utf8').match(/^JAVA_VERSION="(\d+)/m)?.[1];
  } catch {
    return undefined;
  }
};

function findJava21(configured) {
  const children = (dir, ...tail) =>
    existsSync(dir) ? readdirSync(dir).map((name) => join(dir, name, ...tail)) : [];
  const candidates = [
    configured,
    process.env.JAVA_HOME,
    ...children('C:/Program Files/Eclipse Adoptium'),
    ...children('C:/Program Files/Java'),
    ...children(join(process.env.USERPROFILE ?? process.env.HOME ?? '', '.jdks')),
    ...children('C:/Program Files/JetBrains', 'jbr'),
    ...children('/usr/lib/jvm'),
  ].filter(Boolean);
  const home = candidates.find((c) => majorOf(c) === '21' && existsSync(join(c, 'bin', WIN ? 'javac.exe' : 'javac')));
  return home ?? fail('Không tìm thấy JDK 21. Ghi đường dẫn vào ANTOVA_JAVA_HOME trong file .env.');
}

/** Biến môi trường cho mọi tiến trình con. */
export function loadEnv() {
  const env = { ...readEnv(), ...process.env };
  env.JAVA_HOME = findJava21(env.ANTOVA_JAVA_HOME);
  return env;
}

/** Ưu tiên mvnd vì nó giữ Maven chạy nền, build lại nhanh hơn nhiều. */
function findMaven() {
  const dirs = (process.env.PATH ?? process.env.Path ?? '').split(delimiter).filter(Boolean);
  const names = WIN ? ['mvnd.exe', 'mvnd.cmd'] : ['mvnd'];
  for (const dir of dirs) {
    // Bản mvnd kèm sẵn mvn ở <mvnd>/mvn/bin, còn mvnd nằm ở <mvnd>/bin.
    for (const place of [dir, join(dir, '..', '..', 'bin')]) {
      const hit = names.map((n) => join(place, n)).find(existsSync);
      if (hit) return hit;
    }
  }
  const mvn = dirs.map((d) => join(d, WIN ? 'mvn.cmd' : 'mvn')).find(existsSync);
  return mvn ?? fail('Không tìm thấy Maven. Cài mvnd hoặc mvn rồi thêm vào PATH.');
}

let maven;
export const mavenCommand = (...args) => [(maven ??= findMaven()), '-f', at('backend', 'pom.xml'), '-B', '-ntp', ...args];
export const nodeTool = (path, ...args) => [process.execPath, at('frontend', 'node_modules', path), ...args];
export const python = () => at('ai-service', '.venv', WIN ? 'Scripts/python.exe' : 'bin/python');

export function start([command, ...args], options = {}) {
  // File .cmd phải chạy qua shell trên Windows, nên tự bọc ngoặc cho đường dẫn có dấu cách.
  const shell = WIN && command.endsWith('.cmd');
  const quote = (s) => (shell && /\s/.test(s) ? `"${s}"` : s);
  return spawn(quote(command), args.map(quote), { cwd: ROOT, shell, stdio: ['ignore', 'pipe', 'pipe'], ...options });
}

/** Chạy tới khi xong, gom output lại để các việc song song không in lẫn vào nhau. */
export function run(command, options) {
  return new Promise((resolve) => {
    let output = '';
    const child = start(command, options);
    child.stdout.on('data', (d) => (output += d));
    child.stderr.on('data', (d) => (output += d));
    child.on('error', (e) => resolve({ code: 1, output: output + e.message }));
    child.on('close', (code) => resolve({ code: code ?? 1, output }));
  });
}

export function killTree(child) {
  if (!child?.pid || child.exitCode !== null) return;
  if (WIN) spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F'], { stdio: 'ignore' });
  else child.kill('SIGTERM');
}
