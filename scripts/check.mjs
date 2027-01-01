// Chạy các bước kiểm tra song song. In log của bước lỗi, và cảnh báo của bước đạt.
import { at, loadEnv, mavenCommand, nodeTool, python, run } from './lib.mjs';

const frontend = { cwd: at('frontend') };
const lint = { name: 'Frontend ESLint', command: () => nodeTool('eslint/bin/eslint.js', '.', '--cache', '--cache-location', 'node_modules/.cache/eslint'), options: frontend, warns: true };
const types = { name: 'Frontend kiểu dữ liệu', command: () => nodeTool('typescript/bin/tsc', '--noEmit'), options: frontend };
const rules = { name: 'Kích thước mã và golden ref', command: () => [process.execPath, at('scripts/check-rules.mjs')], warns: true };
// Node tự mở rộng mẫu **, không cần shell.
const scripts = { name: 'Script test', command: () => [process.execPath, '--test', 'scripts/**/*.test.mjs'] };
const TASKS = {
  arch: [{ name: 'Backend ArchUnit', command: () => mavenCommand('-o', 'test', '-Dtest=ArchitectureTest'), java: true }],
  be: [{ name: 'Backend test', command: () => mavenCommand('-o', 'test'), java: true }],
  lint: [lint],
  rules: [rules],
  scripts: [scripts],
  fe: [lint, types],
  ai: [{ name: 'FastAPI test', command: () => [python(), '-m', 'pytest', '-q'], options: { cwd: at('ai-service') } }],
  build: [
    { name: 'Backend jar', command: () => mavenCommand('package', '-DskipTests'), java: true },
    types,
    { name: 'Frontend bundle', command: () => nodeTool('vite/bin/vite.js', 'build'), options: frontend },
  ],
};

const tasks = process.argv.slice(2).flatMap((name) => TASKS[name] ?? []);
const env = tasks.some((t) => t.java) ? loadEnv() : process.env;
// Biến môi trường đè application-test.yml: khóa nhập trong .env làm TenderImportTest nhận 401,
// còn SPRING_DATASOURCE_* khiến test chạy thẳng vào database thật.
for (const name of Object.keys(env)) {
  if (/^(ANTOVA_IMPORT_KEY$|SPRING_DATASOURCE_)/i.test(name)) delete env[name];
}
const results = await Promise.all(tasks.map(async (t) => {
  const began = Date.now();
  const { code, output } = await run(t.command(), { ...t.options, env });
  console.log(`${code === 0 ? 'ĐẠT ' : 'LỖI '} ${t.name} (${((Date.now() - began) / 1000).toFixed(1)}s)`);
  return { ...t, code, output };
}));
const failed = results.filter((r) => r.code !== 0);
// Bước có warns chỉ in ra khi có điều cần báo, nên log khác rỗng nghĩa là có cảnh báo.
for (const w of results.filter((r) => r.code === 0 && r.warns && r.output.trim())) console.log(`\n===== Cảnh báo: ${w.name}\n${w.output.trimEnd()}`);
for (const f of failed) console.log(`\n===== ${f.name}\n${f.output}`);
process.exit(failed.length ? 1 : 0);
