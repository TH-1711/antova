// Kiểm tra golden ref: link còn đúng, component chung đã được ghi, mẫu đủ gọn để chép theo.
import { readFileSync } from 'node:fs';
import { posix } from 'node:path';
import { at } from '../lib.mjs';

const GOLDEN = /^golden\/.+\.md$|(^|\/)GOLDEN\.md$/;
const COMPONENT = /^frontend\/src\/components\/[^/]+\.tsx$/;

/** Mọi link trong golden ref, đổi thành đường dẫn tính từ gốc repo. Bỏ qua khối mã và link web. */
export function readLinks(files) {
  return files.filter((file) => GOLDEN.test(file)).flatMap((source) => {
    const text = readFileSync(at(source), 'utf8').replace(/^```[\s\S]*?^```/gm, '');
    return [...text.matchAll(/\]\(([^)#\s]+)[^)]*\)/g)]
      .map(([, href]) => href)
      .filter((href) => !/^\w+:/.test(href))
      .map((href) => ({ source, target: posix.join(posix.dirname(source), href).replace(/\/$/, '') }));
  });
}

/** So với danh sách từ git để bắt cả lỗi sai chữ hoa, chữ thường mà Windows bỏ qua. */
const covers = (target, file) => file === target || file.startsWith(`${target}/`);

export function findBrokenLinks(links, files) {
  return links.filter(({ target }) => !files.some((file) => covers(target, file)))
    .map(({ source, target }) => `${source}: mẫu không tồn tại: ${target}`);
}

export function findUnlistedComponents(links, files) {
  const listed = new Set(links.filter((l) => l.source === 'golden/frontend.md').map((l) => l.target));
  return files.filter((file) => COMPONENT.test(file) && !listed.has(file))
    .map((file) => `${file}: component chung chưa được ghi trong golden/frontend.md`);
}

/** File được golden/ trỏ tới, trực tiếp hoặc qua thư mục. */
export function goldenFiles(links, files) {
  const targets = links.filter((l) => l.source.startsWith('golden/')).map((l) => l.target);
  return new Set(files.filter((file) => targets.some((target) => covers(target, file))));
}
