// Biến kết quả của dump_python thành các nút, lời gọi và endpoint của ai-service.
import { relative } from 'node:path';
import { ROOT } from '../lib.mjs';

const toRepoPath = (path) => relative(ROOT, path).replaceAll('\\', '/');
const idOf = (module) => `p:${module}`;

/** "app.llm.client.ClaudeClient.ask" thành ref tới file app.llm.client và hàm ClaudeClient.ask. */
function resolveDotted(dotted, modules) {
  const parts = dotted.split('.');
  for (let cut = parts.length; cut > 0; cut -= 1) {
    const module = modules.get(parts.slice(0, cut).join('.'));
    if (!module) continue;
    const name = parts.slice(cut).join('.');
    const found = module.methods.find((m) => m.name === name || m.name === `${name}.__init__`);
    return found ? `${idOf(module.module)}#${found.name}` : undefined;
  }
  return undefined;
}

function resolveCall(call, method, file, modules) {
  const [head, ...rest] = call.split('.');
  if (head === 'self' && rest.length === 1) {
    return resolveDotted(`${file.module}.${method.owner}.${rest[0]}`, modules);
  }
  // Tham số có khai báo kiểu là một lớp thì lời gọi trỏ tới hàm của lớp đó.
  const typed = method.params.find((p) => p.startsWith(`${head}: `))?.split(': ')[1].split(/[ [|]/)[0];
  if (typed && rest.length === 1) {
    return resolveDotted(`${file.imports[typed] ?? `${file.module}.${typed}`}.${rest[0]}`, modules);
  }
  const imported = file.imports[head];
  return resolveDotted(imported ? [imported, ...rest].join('.') : `${file.module}.${call}`, modules);
}

function toNode(file, modules) {
  const [, folder, ...rest] = file.module.split('.');
  return {
    id: idOf(file.module), side: 'python', module: 'ai-service', layer: rest.length ? folder : 'gốc',
    // Nhiều thư mục cùng có router.py, service.py nên tên phải kèm thư mục.
    name: `${[...(rest.length ? [folder] : []), file.module.split('.').at(-1)].join('/')}.py`, file: toRepoPath(file.file), line: 1, doc: file.doc,
    kind: 'file', annotations: [], parents: [], fields: [], nested: file.classes,
    methods: file.methods.map((m) => ({
      name: m.name, line: m.line, params: m.params, returns: m.returns, annotations: m.annotations,
      doc: m.doc, public: m.public,
      calls: [...new Set(m.calls.map((c) => resolveCall(c, m, file, modules)).filter(Boolean))].map((ref) => ({ ref })),
    })),
  };
}

export function linkPython(files) {
  const modules = new Map(files.map((file) => [file.module, file]));
  const endpoints = files.flatMap((file) => file.methods.filter((m) => m.route).map((m) => ({
    side: 'python', ...m.route, ref: `${idOf(file.module)}#${m.name}`,
  })));
  return { nodes: files.map((file) => toNode(file, modules)), endpoints };
}
