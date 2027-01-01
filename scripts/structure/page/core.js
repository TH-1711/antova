// Chỉ mục dữ liệu, hàm dựng chuỗi HTML và bảng chi tiết bên phải.
const NODES = new Map(DATA.nodes.map((n) => [n.id, n]));
const TABLES = new Map(DATA.tables.map((t) => [t.name, t]));
const LAYERS = ['controller', 'job', 'service', 'logic', 'repo', 'entity', 'dto'];
const $ = (selector) => document.querySelector(selector);
const esc = (text) => String(text ?? '').replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
const views = {};

function kindOf(node) {
  if (node.side === 'python') return 'ai';
  return LAYERS.includes(node.layer) ? node.layer : 'other';
}

const methodsOf = (ref) => {
  const [id, name] = ref.split('#');
  return { node: NODES.get(id), methods: NODES.get(id).methods.filter((m) => m.name === name), name };
};

/** Nút bấm mở một hàm, một lớp hoặc một bảng. */
function refButton(ref, label) {
  const [id, name] = ref.split('#');
  const node = NODES.get(id);
  return `<button data-open="${esc(ref)}">${icon(kindOf(node))} ${esc(label ?? `${node.name}${name ? `.${name}` : ''}`)}</button>`;
}

const tableButton = (name) => `<button data-table="${esc(name)}">${icon('table')} ${esc(name)}</button>`;

function signature(method) {
  const returns = method.returns ? `: ${method.returns}` : '';
  return `${method.name}(${method.params.join(', ')})${returns}`;
}

function callLinks(method) {
  if (!method.calls.length) return '';
  const links = method.calls.map((c) => refButton(c.ref)).join('');
  return `<div class="links">gọi tới: ${links}</div>`;
}

function methodHtml(node, method, selected) {
  return `<div class="method${method.name === selected ? ' on' : ''}">
    <code>${method.public ? '' : '<span class="tag">nội bộ</span> '}<b>${esc(signature(method))}</b></code>
    ${method.annotations.length ? `<p class="mono">${esc(method.annotations.join(' '))}</p>` : ''}
    ${method.doc ? `<p>${esc(method.doc)}</p>` : ''}
    <p class="mono">${esc(node.file)}:${method.line}</p>${callLinks(method)}</div>`;
}

function listHtml(title, items) {
  return items.length ? `<h3>${title}</h3>${items.map((i) => `<div class="mono">${esc(i)}</div>`).join('')}` : '';
}

function showDetail(html) {
  const panel = $('#detail');
  panel.hidden = false;
  panel.innerHTML = `<button data-close>Đóng</button>${html}`;
  panel.scrollTop = 0;
  // Màn hẹp thì bảng chi tiết nằm dưới cùng, phải cuộn tới mới thấy.
  if (window.innerWidth <= 900) panel.scrollIntoView();
}

function showNode(ref) {
  const [id, selected] = ref.split('#');
  const node = NODES.get(id);
  const table = node.table ?? node.repoTable;
  showDetail(`<h2>${icon(kindOf(node))} ${esc(node.name)}</h2>
    <div class="tag">${esc(node.module)} / ${esc(node.layer)}</div>
    <p class="mono">${esc(node.file)}:${node.line}</p>
    ${node.doc ? `<p>${esc(node.doc)}</p>` : ''}
    ${table && TABLES.has(table) ? `<div class="links">bảng: ${tableButton(table)}</div>` : ''}
    ${listHtml('Annotation', node.annotations)}${listHtml('Kế thừa', node.parents)}
    ${listHtml('Trường', node.fields)}${listHtml('Kiểu lồng bên trong', node.nested)}
    ${node.methods.length ? '<h3>Hàm</h3>' : ''}${node.methods.map((m) => methodHtml(node, m, selected)).join('')}`);
  $('#detail .method.on')?.scrollIntoView({ block: 'nearest' });
}
