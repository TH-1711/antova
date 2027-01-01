// Luồng của một endpoint: đi theo lời gọi từ controller tới bảng, FastAPI và LLM.
const routeKey = (e) => `${e.side} ${e.verb} ${e.path}`;
const MAX_DEPTH = 14;

function edgeTag(call) {
  if (call.http) return `<span class="tag">HTTP ${esc(call.http)}</span> `;
  return call.event ? `<span class="tag">sự kiện ${esc(call.event)} · chạy sau commit</span> ` : '';
}

/** Mỗi hàm chỉ bung một lần trong một luồng, để cây không lặp vô tận. */
function stepHtml(call, seen, depth) {
  const { node, methods, name } = methodsOf(call.ref);
  // Lời gọi tới entity và DTO chủ yếu là getter, đưa vào cây thì che mất đường đi chính.
  const calls = methods.flatMap((m) => m.calls)
    .filter((c) => !['entity', 'dto'].includes(kindOf(methodsOf(c.ref).node)));
  const repeated = seen.has(call.ref);
  seen.add(call.ref);
  const children = repeated || depth > MAX_DEPTH ? '' : calls.map((c) => stepHtml(c, seen, depth + 1)).join('');
  const table = node.repoTable && TABLES.has(node.repoTable) ? `<li>${tableButton(node.repoTable)}</li>` : '';
  const more = repeated && calls.length ? ' <span class="tag">đã bung ở trên</span>' : '';
  return `<li>${edgeTag(call)}<button class="step" data-open="${esc(call.ref)}">${icon(kindOf(node))}
    <span><b>${esc(node.name)}</b>.${esc(name)}</span></button>${more}
    ${children || table ? `<ul>${children}${table}</ul>` : ''}</li>`;
}

function routeList(selected) {
  const groups = new Map();
  for (const e of DATA.endpoints) {
    const { module } = NODES.get(e.ref.split('#')[0]);
    groups.set(module, [...(groups.get(module) ?? []), e]);
  }
  return [...groups].map(([module, list]) => `<h3>${esc(module)} (${list.length})</h3>${list.map((e) =>
    `<button data-go="flow:${esc(routeKey(e))}" class="${routeKey(e) === selected ? 'on' : ''}">
      <span class="verb">${e.verb}</span><span>${esc(e.path)}</span></button>`).join('')}`).join('');
}

views.flow = (key = routeKey(DATA.endpoints[0])) => {
  const endpoint = DATA.endpoints.find((e) => routeKey(e) === key);
  const scrolled = $('#view .routes')?.scrollTop ?? 0;
  $('#view').innerHTML = `<div class="flow"><div class="routes">${routeList(key)}</div>
    <div class="tree"><h2><span class="verb">${endpoint.verb}</span> ${esc(endpoint.path)}</h2>
    <ul>${stepHtml({ ref: endpoint.ref }, new Set(), 0)}</ul></div></div>`;
  $('#view .routes').scrollTop = scrolled;
};
