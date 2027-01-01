// Sinh docs/cau-truc-backend.html từ mã nguồn hiện tại. Chạy: npm run docs:arch
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { at, fail, loadEnv, python, run } from '../lib.mjs';
import { linkJava } from './link-java.mjs';
import { linkPython } from './link-python.mjs';
import { readTables } from './read-sql.mjs';

const OUTPUT = 'docs/cau-truc-backend.html';
const PAGE = at('scripts/structure/page');
const SCRIPTS = ['icons.js', 'core.js', 'overview.js', 'explorer.js', 'flow.js', 'database.js', 'main.js'];

async function dump(command, options) {
  const { code, output } = await run(command, options);
  if (code !== 0) fail(`Không đọc được mã nguồn:\n${output}`);
  return JSON.parse(output.slice(output.indexOf('[')));
}

function dumpJava() {
  const env = loadEnv();
  const java = join(env.JAVA_HOME, 'bin', 'java');
  const source = at('backend/src/main/java/vn/antova');
  return dump([java, '-Dstdout.encoding=UTF-8', at('scripts/structure/DumpJava.java'), source], { env });
}

const dumpPython = () => dump([python(), '-X', 'utf8', at('scripts/structure/dump_python.py'), at('ai-service/app')]);

/** Gắn module cho bảng và ghi repo nào đọc ghi bảng đó. */
function withOwners(tables, nodes) {
  return tables.map((table) => {
    const entity = nodes.find((node) => node.table === table.name);
    const repos = nodes.filter((node) => node.repoTable === table.name).map((node) => node.id);
    const module = entity?.module ?? (table.name.startsWith('ai.') ? 'ai-service' : 'khác');
    return { ...table, module, entity: entity?.id, repos };
  });
}

function render(data) {
  const read = (name) => readFileSync(join(PAGE, name), 'utf8');
  const json = JSON.stringify(data).replaceAll('<', '\\u003c');
  return read('template.html')
    .replace('/*STYLE*/', () => read('page.css'))
    .replace('/*DATA*/', () => json)
    .replace('/*SCRIPT*/', () => SCRIPTS.map(read).join('\n'));
}

const [javaTypes, pythonFiles] = await Promise.all([dumpJava(), dumpPython()]);
const ai = linkPython(pythonFiles);
const java = linkJava(javaTypes, ai.endpoints);
const nodes = [...java.nodes, ...ai.nodes];
const branch = (await run(['git', 'log', '-1', '--format=%h %cs'])).output.trim();
const data = { commit: branch, nodes, endpoints: [...java.endpoints, ...ai.endpoints], tables: withOwners(readTables(), nodes) };
mkdirSync(at('docs'), { recursive: true });
writeFileSync(at(OUTPUT), render(data));
const count = (side) => data.endpoints.filter((e) => e.side === side).length;
console.log(`[antova] ${OUTPUT}: ${java.nodes.length} lớp Java, ${ai.nodes.length} file Python, `
  + `${count('java')} + ${count('python')} endpoint, ${data.tables.length} bảng`);
