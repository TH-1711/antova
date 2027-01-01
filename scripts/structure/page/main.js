// Chuyển tab theo địa chỉ sau dấu #, tìm kiếm và bắt sự kiện bấm.
const TABS = [['overview', 'module', 'Tổng quan'], ['explore', 'service', 'Module'], ['flow', 'controller', 'Luồng endpoint'], ['database', 'table', 'Database']];

function render() {
  const hash = decodeURIComponent(location.hash.slice(1));
  const cut = hash.indexOf(':');
  const name = (cut < 0 ? hash : hash.slice(0, cut)) || 'overview';
  const argument = cut < 0 ? undefined : hash.slice(cut + 1);
  $('#detail').hidden = true;
  $('#tabs').innerHTML = TABS.map(([id, kind, label]) =>
    `<button data-go="${id}" class="${id === name ? 'on' : ''}">${icon(kind)} ${label}</button>`).join('');
  (views[name] ?? views.overview)(argument);
}

const go = (target) => {
  location.hash = encodeURIComponent(target);
};

function entries() {
  const nodes = DATA.nodes.map((n) => ({ text: n.name, kind: kindOf(n), open: n.id, note: n.module }));
  const methods = DATA.nodes.flatMap((n) => n.methods.map((m) => (
    { text: `${n.name}.${m.name}`, kind: kindOf(n), open: `${n.id}#${m.name}`, note: n.module })));
  const routes = DATA.endpoints.map((e) => (
    { text: `${e.verb} ${e.path}`, kind: 'controller', to: `flow:${routeKey(e)}`, note: 'endpoint' }));
  const tables = DATA.tables.map((t) => ({ text: t.name, kind: 'table', to: `database:${t.name}`, note: 'bảng' }));
  return [...routes, ...tables, ...nodes, ...methods];
}

const INDEX = entries();

function search(query) {
  const words = query.toLowerCase().split(/\s+/).filter(Boolean);
  const hits = words.length ? INDEX.filter((e) => words.every((w) => e.text.toLowerCase().includes(w))).slice(0, 30) : [];
  $('#hits').hidden = !words.length;
  $('#hits').innerHTML = hits.map((e) => `<li><button ${e.open ? `data-open="${esc(e.open)}"` : `data-go="${esc(e.to)}"`}>
    ${icon(e.kind)} <span>${esc(e.text)}</span> <span class="tag">${esc(e.note)}</span></button></li>`).join('')
    || '<li>Không tìm thấy</li>';
}

function onClick(event) {
  const target = event.target.closest('[data-open], [data-go], [data-table], [data-close]');
  if (!event.target.closest('.search') || target) $('#hits').hidden = true;
  if (!target) return;
  const { open, go: to, table } = target.dataset;
  if (open) showNode(open);
  else if (to) go(to);
  else if (table && location.hash.startsWith('#database')) go(`database:${table}`);
  else if (table) showTable(table);
  else $('#detail').hidden = true;
}

document.addEventListener('click', onClick);
document.addEventListener('keydown', (event) => {
  if (event.key === 'Escape') $('#hits').hidden = $('#detail').hidden = true;
  if (event.key === 'Enter' && event.target.closest('[data-go], [data-table]')) onClick(event);
});
$('#q').addEventListener('input', (event) => search(event.target.value));
window.addEventListener('hashchange', render);
$('#foot').textContent = `Sinh từ commit ${DATA.commit} (gồm cả thay đổi chưa commit). Quan hệ "gọi tới" suy ra từ mã nguồn `
  + 'nên có thể sót lời gọi qua biến không khai báo kiểu hoặc qua chuỗi gọi nối tiếp. Chạy lại: npm run docs:arch';
render();
