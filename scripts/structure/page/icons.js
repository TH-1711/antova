// Icon nét vẽ trên khung 24×24, vẽ riêng cho trang này.
const PATHS = {
  controller: 'M4 4h16v16H4z M4 9h16 M7 6.5h.01 M10 6.5h.01 M8 14h8 M13 11.5l3 2.5-3 2.5',
  job: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18z M12 7v5l3.5 2',
  service: 'M12 8.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 0 0 0-7z M12 2v3 M12 19v3 M2 12h3 M19 12h3 M5 5l2 2 M17 17l2 2 M5 19l2-2 M17 7l2-2',
  logic: 'M12 3l9 9-9 9-9-9z M9 12l2 2 4-4',
  repo: 'M4 6c0-1.7 3.6-3 8-3s8 1.3 8 3-3.6 3-8 3-8-1.3-8-3z M4 6v6c0 1.7 3.6 3 8 3s8-1.3 8-3V6 M4 12v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6',
  entity: 'M12 3l8 4.5v9L12 21l-8-4.5v-9z M4 7.5l8 4.5 8-4.5 M12 12v9',
  dto: 'M6 3h9l4 4v14H6z M15 3v4h4 M9 12h7 M9 16h7',
  table: 'M3 5h18v14H3z M3 10h18 M3 15h18 M10 10v9',
  ai: 'M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z M19 3v4 M17 5h4',
  other: 'M14 6a4 4 0 0 0-5 5l-6 6 3 3 6-6a4 4 0 0 0 5-5l-3 3-3-3z',
  module: 'M3 6h7l2 2h9v11H3z',
  browser: 'M3 4h18v16H3z M3 9h18 M6 6.5h.01 M9 6.5h.01',
  llm: 'M7 18a4 4 0 0 1-1-7.9A6 6 0 0 1 18 9a4.5 4.5 0 0 1-.5 9z M9 13h.01 M12 13h.01 M15 13h.01',
};

const icon = (kind, extra = '') =>
  `<svg class="icon k-${kind} ${extra}" viewBox="0 0 24 24" aria-hidden="true"><path d="${PATHS[kind] ?? PATHS.other}"/></svg>`;

/** Icon đặt trong sơ đồ SVG tại (x, y). */
const iconAt = (kind, x, y, size = 24) =>
  `<g class="k-${kind}" transform="translate(${x} ${y}) scale(${size / 24})"><path d="${PATHS[kind]}" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/></g>`;
