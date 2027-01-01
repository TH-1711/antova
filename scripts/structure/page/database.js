// Sơ đồ quan hệ: mỗi module một cột, đường nối là khóa ngoại.
const WIDTH = 190;
const GAP = 90;

function tableLayout() {
  const modules = [...new Set(DATA.tables.map((t) => t.module))];
  const places = new Map();
  modules.forEach((module, column) => {
    DATA.tables.filter((t) => t.module === module).forEach((table, row) => {
      places.set(table.name, { x: 20 + column * (WIDTH + GAP), y: 40 + row * 62 });
    });
  });
  return { modules, places };
}

function foreignWire(from, to, places) {
  const a = places.get(from);
  const b = places.get(to);
  if (!a || !b) return '';
  const right = b.x > a.x;
  const start = [a.x + (right ? WIDTH : 0), a.y + 22];
  const end = [b.x + (b.x < a.x ? WIDTH : 0), b.y + 22];
  const bend = a.x === b.x ? -45 : (right ? 45 : -45);
  const second = a.x === b.x ? end[0] - 45 : end[0] - bend;
  return `<path class="wire" data-from="${from}" data-to="${to}" d="M${start} C${start[0] + bend} ${start[1]} ${second} ${end[1]} ${end}" marker-end="url(#fk)"/>`;
}

function tableBox(table, { x, y }, selected) {
  return `<g class="node${table.name === selected ? ' on' : ''}" data-table="${esc(table.name)}" tabindex="0">
    <rect class="box" x="${x}" y="${y}" width="${WIDTH}" height="44" rx="10"/>${iconAt('table', x + 10, y + 11, 22)}
    <text x="${x + 40}" y="${y + 20}" font-weight="600">${esc(table.name)}</text>
    <text class="soft" x="${x + 40}" y="${y + 35}">${table.columns.length} cột · ${table.fks.length} khóa ngoại</text></g>`;
}

views.database = (selected) => {
  const { modules, places } = tableLayout();
  const width = 40 + modules.length * (WIDTH + GAP);
  const height = 60 + Math.max(...[...places.values()].map((p) => p.y));
  const heads = modules.map((m, i) => `<text class="soft" x="${20 + i * (WIDTH + GAP)}" y="22">${esc(m)}</text>`);
  const lines = DATA.tables.flatMap((t) => t.fks.map((fk) => foreignWire(t.name, fk.table, places)));
  $('#view').innerHTML = `<h2>${icon('table')} ${DATA.tables.length} bảng. Bấm một bảng để xem cột và quan hệ</h2>
    <div class="scroll"><svg class="map" width="${width}" height="${height}">
    <defs><marker id="fk" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="7" markerHeight="7" orient="auto"><path d="M0 0L8 4L0 8z" fill="currentColor"/></marker></defs>
    ${heads.join('')}${lines.join('')}
    ${DATA.tables.map((t) => tableBox(t, places.get(t.name), selected)).join('')}</svg></div>`;
  if (selected) showTable(selected);
};

function showTable(name) {
  const table = TABLES.get(name);
  document.querySelectorAll('#view .wire').forEach((path) => {
    const touches = path.dataset.from === name || path.dataset.to === name;
    path.classList.toggle('on', touches);
    path.classList.toggle('dim', !touches);
  });
  const target = (column) => table.fks.find((fk) => fk.column === column)?.table;
  const rows = table.columns.map((c) => `<tr><td class="mono"><b>${esc(c.name)}</b>${c.primary ? ' <span class="tag">PK</span>' : ''}</td>
    <td class="mono">${esc(c.type)}${c.required ? '' : ' · được trống'}</td>
    <td>${target(c.name) ? tableButton(target(c.name)) : ''}</td></tr>`).join('');
  const usedBy = DATA.tables.filter((t) => t.fks.some((fk) => fk.table === name)).map((t) => tableButton(t.name));
  const owners = [table.entity, ...table.repos].filter(Boolean).map((id) => refButton(id)).join('');
  showDetail(`<h2>${icon('table')} ${esc(name)}</h2><p class="mono">${esc(table.file)}</p>
    <table>${rows}</table>
    ${owners ? `<h3>Entity và repo</h3><div class="links">${owners}</div>` : ''}
    ${usedBy.length ? `<h3>Bảng khác trỏ tới</h3><div class="links">${usedBy.join('')}</div>` : ''}`);
}
