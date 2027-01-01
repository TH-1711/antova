// Một lệnh chạy cả backend và frontend, có hot reload. Thêm --ai để chạy kèm FastAPI,
// --local để dùng database trong Docker dù .env đang trỏ sang Neon.
//
// Backend: chạy thẳng `java` trên target-dev/classes. Khi file đổi, mvnd biên dịch lại; biên dịch xong
// mới chạm .reloadtrigger để Spring DevTools restart, nên lỗi cú pháp không làm sập app đang chạy.
import { spawnSync } from 'node:child_process';
import { existsSync, readFileSync, watch, writeFileSync } from 'node:fs';
import { connect } from 'node:net';
import { delimiter, join } from 'node:path';
import { at, createEnv, fail, killTree, loadEnv, mavenCommand, nodeTool, python, run, start } from './lib.mjs';

const withAi = process.argv.includes('--ai');
const children = [];
let stopping = false;

function stop(code = 0) {
  if (stopping) return;
  stopping = true;
  children.forEach(killTree);
  process.exit(code);
}
process.on('SIGINT', () => stop());
process.on('SIGTERM', () => stop());

const COLORS = { api: 34, web: 32, ai: 35, dev: 36 };
const log = (tag, text) => process.stdout.write(`\x1b[${COLORS[tag]}m[${tag}]\x1b[0m ${text}\n`);

function serve(tag, command, options) {
  const child = start(command, options);
  children.push(child);
  for (const stream of [child.stdout, child.stderr]) {
    let rest = '';
    stream.setEncoding('utf8').on('data', (chunk) => {
      const lines = (rest + chunk).split(/\r?\n/);
      rest = lines.pop();
      lines.forEach((line) => log(tag, line));
    });
  }
  child.on('error', (e) => log(tag, e.message));
  child.on('exit', (code) => {
    if (stopping) return;
    log(tag, `đã dừng (mã ${code}). Tắt phần còn lại.`);
    stop(1);
  });
}

const isOpen = (port) => new Promise((resolve) => {
  const socket = connect({ port, host: '127.0.0.1' });
  const done = (open) => { socket.destroy(); resolve(open); };
  socket.setTimeout(1000, () => done(false)).on('connect', () => done(true)).on('error', () => done(false));
});

async function ensureDatabase(env) {
  // Tự khai ANTOVA_NEON_DB_URL nghĩa là dùng database khác, không đụng tới Docker.
  if (env.ANTOVA_NEON_DB_URL || (await isOpen(5434))) return;
  if (spawnSync('docker', ['info'], { stdio: 'ignore' }).status !== 0) {
    fail('Database chưa chạy. Mở Docker Desktop, chờ báo sẵn sàng rồi chạy lại.');
  }
  log('dev', 'Đang bật PostgreSQL…');
  const { status } = spawnSync('docker', ['compose', 'up', '-d', '--wait', 'db'], { cwd: at(), env, stdio: 'inherit' });
  if (status !== 0) fail('Không bật được PostgreSQL.');
}

const EMBEDDER_PORT = 8090;

/** Chỉ bật container khi .env trỏ ANTOVA_EMBEDDER_URL vào đúng cổng của nó. Không chờ nó sẵn sàng. */
async function ensureEmbedder(env) {
  const local = new RegExp(`^http://(127\\.0\\.0\\.1|localhost):${EMBEDDER_PORT}/?$`);
  if (!local.test(env.ANTOVA_EMBEDDER_URL ?? '') || (await isOpen(EMBEDDER_PORT))) return;
  log('dev', 'Đang bật máy chủ vector BGE-M3. Lần đầu tải mô hình khoảng 2,3 GB, trong lúc đó TovaBot tìm bằng chữ.');
  // Image chia theo loại máy, chạy nhầm loại thì Docker giả lập và chậm đi nhiều lần.
  const tag = env.ANTOVA_EMBEDDER_IMAGE_TAG || (process.arch === 'arm64' ? 'cpu-arm64-1.10.1' : 'cpu-1.10.1');
  const composeEnv = { ...env, ANTOVA_EMBEDDER_IMAGE_TAG: tag };
  const { status } = spawnSync('docker', ['compose', 'up', '-d', 'embedder'], { cwd: at(), env: composeEnv, stdio: 'inherit' });
  if (status !== 0) log('dev', 'Không bật được máy chủ vector. TovaBot vẫn chạy, tìm bằng chữ và dẫn chiếu.');
}

createEnv();
const env = loadEnv();
// --local: bỏ cấu hình Neon trong .env để backend dùng PostgreSQL trong Docker.
if (process.argv.includes('--local')) {
  for (const name of Object.keys(env)) if (name.startsWith('ANTOVA_NEON_DB_')) delete env[name];
}
if (!existsSync(at('frontend/node_modules')) || (withAi && !existsSync(python()))) {
  fail('Chưa cài thư viện. Chạy: npm run setup');
}
for (const port of [8085, 9005, ...(withAi ? [8000] : [])]) {
  if (await isOpen(port)) fail(`Cổng ${port} đang có chương trình khác dùng.`);
}

// Thư mục riêng: extension Java của IDE xóa và dựng lại target/classes bất cứ lúc nào.
const BUILD_DIR = 'target-dev';
const inBuildDir = `-Dantova.build.directory=${BUILD_DIR}`;
const classes = at('backend', BUILD_DIR, 'classes');
const classpathFile = at('backend', BUILD_DIR, 'dev-classpath.txt');
const compile = () => run(mavenCommand('-o', '-q', inBuildDir, 'compile'), { env });

async function buildBackend() {
  const { code, output } = await run(
    mavenCommand('-q', inBuildDir, 'compile', 'dependency:build-classpath', '-DincludeScope=runtime', `-Dmdep.outputFile=${classpathFile}`),
    { env },
  );
  if (code !== 0) fail(`Backend biên dịch lỗi:\n${output}`);
}
await Promise.all([ensureDatabase(env), buildBackend()]);
if (withAi) await ensureEmbedder(env);

serve('api', [
  join(env.JAVA_HOME, 'bin', 'java'),
  '-XX:TieredStopAtLevel=1', '-XX:+UseSerialGC', '-Xmx512m', '-Dfile.encoding=UTF-8',
  '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8',
  '-cp', [classes, readFileSync(classpathFile, 'utf8').trim()].join(delimiter),
  'vn.antova.AntovaApplication',
], { env: { ...env, SPRING_PROFILES_ACTIVE: 'dev' }, cwd: at('backend') });
serve('web', nodeTool('vite/bin/vite.js'), { cwd: at('frontend') });
if (withAi) {
  // Chỉ đưa cấu hình AI cho FastAPI, không đưa mật khẩu database hay khóa JWT trong .env.
  const aiEnv = Object.fromEntries(Object.entries(env).filter(([name]) => /^ANTOVA_(AI|LLM|SMARTREADER|VNPT|TOVABOT|EMBEDDER|MCP)_/.test(name)));
  log('dev', `AI chạy ở chế độ ${aiEnv.ANTOVA_AI_MODE || 'mock'}.`);
  serve('ai', [python(), '-m', 'uvicorn', 'app.main:app', '--reload', '--reload-dir', 'app', '--host', '127.0.0.1', '--port', '8000'], { cwd: at('ai-service'), env: { ...process.env, ...aiEnv } });
}

let timer;
let compiling = false;
let dirty = false;
async function recompile() {
  if (compiling) { dirty = true; return; }
  compiling = true;
  do {
    dirty = false;
    const began = Date.now();
    const { code, output } = await compile();
    if (code === 0) {
      writeFileSync(join(classes, '.reloadtrigger'), String(Date.now()));
      log('dev', `Biên dịch xong sau ${((Date.now() - began) / 1000).toFixed(1)}s, backend đang khởi động lại…`);
    } else {
      log('dev', `Biên dịch lỗi, backend vẫn chạy bản cũ:\n${output}`);
    }
  } while (dirty);
  compiling = false;
}
watch(at('backend/src/main'), { recursive: true }, () => {
  clearTimeout(timer);
  timer = setTimeout(recompile, 150);
});
log('dev', 'Mở http://127.0.0.1:9005 khi backend báo "Started AntovaApplication". Ctrl+C để tắt hết.');
