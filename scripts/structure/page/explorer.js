// Bên trong một module: mỗi tầng hoặc thư mục một cột.
const moduleNames = () => [...javaModules(), 'common', 'app', 'ai-service']
  .filter((name) => DATA.nodes.some((n) => n.module === name));

function layersOf(nodes) {
  const names = [...new Set(nodes.map((n) => n.layer))];
  const order = (name) => (LAYERS.includes(name) ? LAYERS.indexOf(name) : LAYERS.length);
  return names.sort((a, b) => order(a) - order(b) || a.localeCompare(b));
}

function chip(node) {
  return `<button class="chip" data-open="${esc(node.id)}">${icon(kindOf(node))}<span>${esc(node.name)}</span>
    <small>${node.methods.length || ''}</small></button>`;
}

views.explore = (module = javaModules()[0]) => {
  const nodes = DATA.nodes.filter((n) => n.module === module).sort((a, b) => a.name.localeCompare(b.name));
  const columns = layersOf(nodes).map((layer) => {
    const inside = nodes.filter((n) => n.layer === layer);
    return `<div class="column"><h2>${icon(kindOf(inside[0]))} ${esc(layer)} <span class="tag">${inside.length}</span></h2>
      ${inside.map(chip).join('')}</div>`;
  });
  const switcher = moduleNames().map((name) =>
    `<button data-go="explore:${name}" class="${name === module ? 'on' : ''}">${esc(name)}</button>`).join(' ');
  $('#view').innerHTML = `<p>${switcher}</p><div class="columns">${columns.join('')}</div>`;
};
