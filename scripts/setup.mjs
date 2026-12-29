// Cài mọi thứ một lần sau khi clone: .env, thư viện frontend, Python và Java.
import { spawnSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { at, createEnv, fail, loadEnv, mavenCommand, python } from './lib.mjs';

const WIN = process.platform === 'win32';
function must(command, args, options = {}) {
  const shell = WIN && /(^npm|\.cmd)$/.test(command);
  const quote = (s) => (shell && /\s/.test(s) ? `"${s}"` : s);
  const { status } = spawnSync(quote(command), args.map(quote), { stdio: 'inherit', shell, ...options });
  if (status !== 0) fail(`Lệnh lỗi: ${command} ${args.join(' ')}`);
}

createEnv();
const env = loadEnv();
must('npm', ['ci'], { cwd: at('frontend'), env });
if (!existsSync(python())) must(WIN ? 'python' : 'python3', ['-m', 'venv', at('ai-service', '.venv')]);
must(python(), ['-m', 'pip', 'install', '-q', '-r', at('ai-service', 'requirements-dev.txt')]);
const [maven, ...args] = mavenCommand('-q', 'test-compile');
must(maven, args, { env });
console.log('\n[antova] Xong. Mở Docker Desktop rồi chạy: npm run dev');
