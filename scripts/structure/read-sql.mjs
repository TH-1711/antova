// Đọc bảng, cột và khóa ngoại từ các file SQL của Liquibase, theo đúng thứ tự trong changelog.
import { readdirSync, readFileSync } from 'node:fs';
import { at } from '../lib.mjs';

const DB = 'backend/src/main/resources/db';
const NOT_COLUMN = /^(constraint|primary|unique|foreign|check)\b/i;

/** changelog.yaml dùng includeAll, nên Liquibase chạy các file theo thứ tự tên. */
const changeFiles = () => readdirSync(at(DB, 'changes')).filter((name) => name.endsWith('.sql')).sort();

/** Tách theo dấu phẩy nằm ngoài mọi cặp ngoặc. */
function splitTopLevel(body) {
  const parts = [''];
  let depth = 0;
  for (const char of body) {
    depth += char === '(' ? 1 : char === ')' ? -1 : 0;
    if (char === ',' && depth === 0) parts.push('');
    else parts[parts.length - 1] += char;
  }
  return parts.map((part) => part.trim()).filter(Boolean);
}

function addColumn(table, definition) {
  const [name, ...rest] = definition.split(/\s+/);
  const text = rest.join(' ');
  const type = text.split(/\s+(?=primary|not|null|unique|references|default|check)/i)[0];
  const column = { name, type, primary: /primary key/i.test(text), required: /not null|primary key/i.test(text) };
  const target = text.match(/references\s+(\w+)/i)?.[1];
  if (target) table.fks.push({ column: name, table: target });
  table.columns.push(column);
}

function addTableRule(table, rule) {
  const foreign = rule.match(/foreign key\s*\(([^)]+)\)\s*references\s+(\w+)/i);
  if (foreign) table.fks.push({ column: foreign[1].trim(), table: foreign[2] });
  const primary = rule.match(/primary key\s*\(([^)]+)\)/i)?.[1].split(',').map((name) => name.trim()) ?? [];
  for (const column of table.columns) column.primary ||= primary.includes(column.name);
}

function createTable(tables, statement, file) {
  const match = statement.match(/^create table\s+(?:if not exists\s+)?([\w.]+)\s*\(([\s\S]*)\)/i);
  if (!match) return;
  const table = { name: match[1], file: `${DB}/changes/${file}`, columns: [], fks: [] };
  for (const part of splitTopLevel(match[2])) {
    if (NOT_COLUMN.test(part)) addTableRule(table, part);
    else addColumn(table, part);
  }
  tables.set(table.name, table);
}

function alterTable(tables, statement) {
  const match = statement.match(/^alter table\s+([\w.]+)\s+([\s\S]+)/i);
  const table = match && tables.get(match[1]);
  if (!table) return;
  const added = match[2].match(/^add column\s+([\s\S]+)/i);
  if (added) addColumn(table, added[1]);
  else addTableRule(table, match[2]);
  const required = match[2].match(/^alter column\s+(\w+)\s+set not null/i)?.[1];
  for (const column of table.columns) column.required ||= column.name === required;
}

export function readTables() {
  const tables = new Map();
  for (const file of changeFiles()) {
    const sql = readFileSync(at(DB, 'changes', file), 'utf8').replace(/--.*$/gm, '');
    for (const statement of sql.split(';').map((part) => part.trim())) {
      createTable(tables, statement, file);
      alterTable(tables, statement);
      const dropped = statement.match(/^drop table\s+(?:if exists\s+)?([\w.]+)/i)?.[1];
      if (dropped) tables.delete(dropped);
    }
  }
  return [...tables.values()];
}
