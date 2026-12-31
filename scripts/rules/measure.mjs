// Đo số dòng của file, số dòng và độ phức tạp của hàm trong Java, TypeScript, JavaScript và Python.
import { existsSync, readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join, relative } from 'node:path';
import { at, loadEnv, python, ROOT, run } from '../lib.mjs';

const MEASURED = /\.(java|tsx?|m?js|py|css)$/;
const SCRIPT = /\.(tsx?|m?js)$/;
const toRepoPath = (path) => relative(ROOT, path).replaceAll('\\', '/');

/** File trong git và file mới chưa commit, bỏ qua file bị .gitignore loại và file đã xóa. */
export async function listFiles() {
  const { code, output } = await run(['git', 'ls-files', '-z', '-co', '--exclude-standard']);
  if (code !== 0) throw new Error(`Không đọc được danh sách file từ git:\n${output}`);
  return output.split('\0').filter((file) => file && existsSync(at(file)));
}

function measureFile(file) {
  const lines = readFileSync(at(file), 'utf8').split(/\r?\n/);
  if (lines.at(-1) === '') lines.pop();
  return { file, line: 1, fileLines: lines.length };
}

/** Dùng luật có sẵn của ESLint với mức 0 để nó báo số đo của mọi hàm. */
async function measureScripts(files) {
  const require = createRequire(at('frontend/package.json'));
  const { ESLint } = require('eslint');
  const eslint = new ESLint({
    cwd: ROOT,
    overrideConfigFile: true,
    allowInlineConfig: false,
    overrideConfig: [{
      files: ['**/*.{ts,tsx,js,mjs}'],
      languageOptions: { parser: require('typescript-eslint').parser },
      rules: { 'max-lines-per-function': ['warn', { max: 0, IIFEs: true }], complexity: ['warn', 0] },
    }],
  });
  const results = await eslint.lintFiles(files);
  return results.flatMap(({ filePath, messages }) => messages.map((m) => toMeasure(toRepoPath(filePath), m)));
}

function toMeasure(file, { ruleId, message, line }) {
  const name = message.match(/'([^']+)'/)?.[1] ?? 'hàm không tên';
  const value = Number(message.match(/too many lines \((\d+)\)|complexity of (\d+)/)?.slice(1).find(Boolean));
  if (!value) throw new Error(`Không đo được ${file}:${line}: ${message}`);
  return { file, line, name, [ruleId === 'complexity' ? 'complexity' : 'functionLines']: value };
}

/** Bộ đo Java và Python in mỗi hàm một dòng: file, dòng, tên, số dòng, độ phức tạp, cách nhau bằng tab. */
async function measureWith(command, options) {
  const { code, output } = await run(command, options);
  if (code !== 0) throw new Error(`Bộ đo bị lỗi:\n${output}`);
  return output.split(/\r?\n/).map((row) => row.split('\t')).filter((cells) => cells.length === 5)
    .map(([file, line, name, lines, complexity]) => (
      { file: toRepoPath(file), line: Number(line), name, functionLines: Number(lines), complexity: Number(complexity) }
    ));
}

function measureJava() {
  const env = loadEnv();
  const java = join(env.JAVA_HOME, 'bin', 'java');
  return measureWith(
    [java, '-XX:TieredStopAtLevel=1', '-Dstdout.encoding=UTF-8', at('scripts/rules/MeasureJava.java'), at('backend/src'), at('scripts')],
    { env },
  );
}

function measurePython() {
  if (!existsSync(python())) throw new Error('Chưa có Python để đo ai-service. Chạy: npm run setup');
  return measureWith([python(), '-X', 'utf8', at('scripts/rules/measure_python.py'), at('ai-service/app'), at('ai-service/tests'), at('data-pipeline'), at('scripts')]);
}

export async function measure(files) {
  const functions = await Promise.all([
    measureScripts(files.filter((file) => SCRIPT.test(file))),
    measureJava(),
    measurePython(),
  ]);
  return [...files.filter((file) => MEASURED.test(file)).map(measureFile), ...functions.flat()];
}
