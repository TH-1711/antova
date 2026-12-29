// Chạy các bước kiểm tra song song, chỉ in log của bước lỗi.
import { at, loadEnv, mavenCommand, nodeTool, python, run } from './lib.mjs';

const frontend = { cwd: at('frontend') };
const lint = { name: 'Frontend ESLint', command: () => nodeTool('eslint/bin/eslint.js', '.', '--cache', '--cache-location', 'node_modules/.cache/eslint'), options: frontend };
const types = { name: 'Frontend kiểu dữ liệu', command: () => nodeTool('typescript/bin/tsc', '--noEmit'), options: frontend };
const TASKS = {
  arch: [{ name: 'Backend ArchUnit', command: () => mavenCommand('-o', 'test', '-Dtest=ArchitectureTest'), java: true }],
  be: [{ name: 'Backend test', command: () => mavenCommand('-o', 'test'), java: true }],
  lint: [lint],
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
const results = await Promise.all(tasks.map(async (t) => {
  const began = Date.now();
  const { code, output } = await run(t.command(), { ...t.options, env });
  console.log(`${code === 0 ? 'ĐẠT ' : 'LỖI '} ${t.name} (${((Date.now() - began) / 1000).toFixed(1)}s)`);
  return { ...t, code, output };
}));
const failed = results.filter((r) => r.code !== 0);
for (const f of failed) console.log(`\n===== ${f.name}\n${f.output}`);
process.exit(failed.length ? 1 : 0);
