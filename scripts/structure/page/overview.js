// Sơ đồ tổng quan: giao diện, các module Spring, FastAPI, database và LLM.
const javaModules = () => [...new Set(DATA.nodes.filter((n) => n.side === 'java').map((n) => n.module))]
  .filter((name) => name !== 'app' && name !== 'common');

/** Cặp module "a>b": a có hàm gọi sang b. */
function moduleLinks() {
  const links = new Set();
  for (const node of DATA.nodes) {
    for (const call of node.methods.flatMap((m) => m.calls)) {
      const target = NODES.get(call.ref.split('#')[0]);
      if (target.module !== node.module && target.module !== 'common') links.add(`${node.module}>${target.module}`);
    }
  }
  return [...links].map((pair) => pair.split('>'));
}

function countOf(module) {
  const nodes = DATA.nodes.filter((n) => n.module === module);
  const methods = nodes.reduce((sum, n) => sum + n.methods.length, 0);
  return `${nodes.length} ${module === 'ai-service' ? 'file' : 'lớp'} · ${methods} hàm`;
}

function box({ id, x, y, w = 210, kind, title, note, open }) {
  return `<g class="node" data-box="${id}" ${open ? `data-go="${open}" tabindex="0"` : ''}>
    <rect class="box" x="${x}" y="${y}" width="${w}" height="62" rx="12"/>${iconAt(kind, x + 14, y + 17, 28)}
    <text x="${x + 54}" y="${y + 27}" font-weight="600">${esc(title)}</text>
    <text class="soft" x="${x + 54}" y="${y + 45}">${esc(note)}</text></g>`;
}

function wire(from, to, [x1, y1], [x2, y2], bend = 60) {
  const path = x1 === x2
    ? `M${x1} ${y1} C${x1 + bend} ${y1} ${x2 + bend} ${y2} ${x2} ${y2}`
    : `M${x1} ${y1} C${x1 + bend} ${y1} ${x2 - bend} ${y2} ${x2} ${y2}`;
  return `<path class="wire" data-from="${from}" data-to="${to}" d="${path}" marker-end="url(#tip)"/>`;
}

function moduleBoxes(modules) {
  return modules.map((name, i) => box({
    id: name, x: 300, y: 30 + i * 100, kind: 'module', title: name, note: countOf(name), open: `explore:${name}`,
  })).join('');
}

function wires(modules, height) {
  const row = (name) => 61 + modules.indexOf(name) * 100;
  const middle = height / 2;
  // Module chỉ gọi FastAPI qua AiClient: nhìn xem hàm AiClient được gọi có gửi HTTP không.
  const sendsHttp = (call) => methodsOf(call.ref).methods.some((m) => m.calls.some((c) => c.http));
  const callsAi = (name) => DATA.nodes.some((n) => n.module === name
    && n.methods.some((m) => m.calls.some(sendsHttp)));
  const between = moduleLinks().filter(([a, b]) => modules.includes(a) && modules.includes(b))
    .map(([a, b]) => wire(a, b, [510, row(a) - 8], [510, row(b) + 8], 40 + Math.abs(row(a) - row(b)) / 4));
  const front = modules.map((name) => wire('frontend', name, [230, middle], [300, row(name)], 40));
  const toAi = modules.filter(callsAi)
    .map((name) => wire(name, 'ai-service', [510, row(name)], [700, middle - 90], 90));
  const toDb = modules.map((name) => wire(name, 'db', [510, row(name) + 18], [700, middle + 90], 90));
  return [...front, ...between, ...toAi, ...toDb,
    wire('ai-service', 'llm', [910, middle - 90], [960, middle - 90], 20),
    wire('ai-service', 'db', [805, middle - 59], [805, middle + 59], 0)].join('');
}

views.overview = () => {
  const modules = javaModules();
  const height = Math.max(420, modules.length * 100 + 120);
  const middle = height / 2;
  $('#view').innerHTML = `<h2>Bấm một khối để xem bên trong, rê chuột để xem nó nối với đâu</h2>
    <div class="scroll"><svg class="map" width="1180" height="${height}" viewBox="0 0 1180 ${height}">
    <defs><marker id="tip" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="7" markerHeight="7" orient="auto"><path d="M0 0L8 4L0 8z" fill="currentColor"/></marker></defs>
    <text class="soft" x="300" y="18">Spring Boot (cổng 8080)</text>
    ${wires(modules, height)}
    ${box({ id: 'frontend', x: 20, y: middle - 31, kind: 'browser', title: 'Frontend', note: 'chỉ gọi Spring Boot', w: 210 })}
    ${moduleBoxes(modules)}
    ${box({ id: 'common', x: 300, y: 30 + modules.length * 100, kind: 'module', title: 'common', note: countOf('common'), open: 'explore:common' })}
    ${box({ id: 'ai-service', x: 700, y: middle - 121, kind: 'ai', title: 'ai-service (FastAPI)', note: countOf('ai-service'), open: 'explore:ai-service' })}
    ${box({ id: 'db', x: 700, y: middle + 59, kind: 'repo', title: 'PostgreSQL', note: `${DATA.tables.length} bảng`, open: 'database' })}
    ${box({ id: 'llm', x: 960, y: middle - 121, kind: 'llm', title: 'LLM', note: 'mock hoặc gọi thật', w: 200 })}
    </svg></div>`;
  highlightOnHover();
};

function highlightOnHover() {
  const map = $('#view svg.map');
  const mark = (id) => map.querySelectorAll('.wire').forEach((path) => {
    const touches = path.dataset.from === id || path.dataset.to === id;
    path.classList.toggle('on', Boolean(id) && touches);
    path.classList.toggle('dim', Boolean(id) && !touches);
  });
  map.querySelectorAll('[data-box]').forEach((g) => {
    g.addEventListener('mouseenter', () => mark(g.dataset.box));
    g.addEventListener('mouseleave', () => mark(null));
  });
}
