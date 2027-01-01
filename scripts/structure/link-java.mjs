// Biến kết quả của DumpJava thành các nút, lời gọi, endpoint và sự kiện.
import { relative } from 'node:path';
import { ROOT } from '../lib.mjs';

const BASE = 'vn.antova';
const LISTENER = /@(TransactionalEventListener|EventListener)\b/;
const MAPPING = /^@(Get|Post|Put|Patch|Delete)Mapping(?:\(([\s\S]*)\))?$/;
const toRepoPath = (path) => relative(ROOT, path).replaceAll('\\', '/');
const snake = (name) => name.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase();

function placeOf(type) {
  const [module = 'app', ...rest] = type.package.slice(BASE.length + 1).split('.').filter(Boolean);
  return { module, layer: rest.join('/') || 'khác' };
}

function toNode(type) {
  const table = type.annotations.join(' ').match(/@Table\([\s\S]*?name\s*=\s*"(\w+)"/)?.[1];
  const entity = type.annotations.some((a) => a.startsWith('@Entity'));
  return {
    id: `j:${type.name}`, side: 'java', name: type.name, ...placeOf(type),
    file: toRepoPath(type.file), line: type.line, doc: type.doc, kind: type.type,
    annotations: type.annotations, parents: type.parents, fields: type.fields, nested: type.nested,
    table: entity ? table ?? snake(type.name) : undefined,
    methods: type.methods.filter((m) => m.name !== '<init>'),
    source: type,
  };
}

const firstString = (text) => text?.match(/"([^"]*)"/)?.[1] ?? '';

function endpointsOf(node) {
  const base = firstString(node.annotations.find((a) => a.startsWith('@RequestMapping')));
  return node.methods.flatMap((method) => {
    const match = method.annotations.map((a) => a.match(MAPPING)).find(Boolean);
    if (!match) return [];
    const path = base + firstString(match[2]);
    return [{ side: 'java', verb: match[1].toUpperCase(), path, ref: `${node.id}#${method.name}` }];
  });
}

/** Bảng mà repo này quản lý, lấy từ BaseRepo<Entity, Id> hoặc BidRunRepo<Entity>. */
function tableOfRepo(node, byName) {
  const entity = node.parents.join(' ').match(/(?:Repo|Repository)<\s*(\w+)/)?.[1];
  return byName.get(entity)?.table;
}

function listenersByEvent(nodes) {
  const listeners = new Map();
  for (const node of nodes) {
    for (const method of node.methods.filter((m) => m.annotations.some((a) => LISTENER.test(a)))) {
      const event = method.paramTypes[0];
      listeners.set(event, [...(listeners.get(event) ?? []), `${node.id}#${method.name}`]);
    }
  }
  return listeners;
}

function callsOf(node, method, byName, listeners, routes) {
  const calls = method.calls.flatMap(({ type, name }) => {
    const target = type ? byName.get(type) : node;
    if (!target) return [];
    const declared = target.methods.some((m) => m.name === name);
    // save, findById... khai báo ở BaseRepo nên không có trong repo con.
    const inherited = tableOfRepo(target, byName) !== undefined;
    return declared || inherited ? [{ ref: `${target.id}#${name}` }] : [];
  });
  const events = method.publishes.flatMap((event) => (listeners.get(event) ?? []).map((ref) => ({ ref, event })));
  const remote = method.strings.flatMap((path) => routes.filter((r) => r.path === path)
    .map((r) => ({ ref: r.ref, http: `${r.verb} ${r.path}` })));
  return [...calls, ...events, ...remote];
}

export function linkJava(types, aiRoutes) {
  const nodes = types.map(toNode);
  const byName = new Map(nodes.map((node) => [node.name, node]));
  const listeners = listenersByEvent(nodes);
  const endpoints = nodes.flatMap(endpointsOf);
  for (const node of nodes) {
    node.repoTable = tableOfRepo(node, byName);
    node.methods = node.methods.map((m) => ({
      name: m.name, line: m.line, params: m.params, returns: m.returns, annotations: m.annotations,
      doc: m.doc, public: m.public, calls: callsOf(node, m, byName, listeners, aiRoutes),
    }));
    delete node.source;
  }
  return { nodes, endpoints };
}
