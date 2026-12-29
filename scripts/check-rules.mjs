// Cảnh báo file, hàm quá dài và golden ref thiếu mẫu. Chỉ golden ref trỏ sai mới làm lệnh lỗi.
import { findBrokenLinks, findUnlistedComponents, goldenFiles, readLinks } from './rules/golden.mjs';
import { GOAL, MAX } from './rules/limits.mjs';
import { listFiles, measure } from './rules/measure.mjs';

const LABELS = { fileLines: 'số dòng của file', functionLines: 'số dòng của hàm', complexity: 'độ phức tạp' };

function exceeded(measures, limits, limitName) {
  return measures.flatMap((m) => Object.keys(LABELS).filter((key) => m[key] > limits[key]).map((key) => (
    `${m.file}:${m.line}: ${m.name ? `${m.name}: ` : ''}${LABELS[key]} là ${m[key]}, ${limitName} ${limits[key]}`
  )));
}

const files = await listFiles();
const links = readLinks(files);
const measures = await measure(files);
const samples = goldenFiles(links, files);

const errors = findBrokenLinks(links, files);
const warnings = [
  ...exceeded(measures, MAX, 'trần'),
  ...exceeded(measures.filter((m) => samples.has(m.file)), GOAL, 'mẫu nên đạt'),
  ...findUnlistedComponents(links, files),
];
for (const text of errors) console.log(`LỖI       ${text}`);
for (const text of warnings) console.log(`CẢNH BÁO  ${text}`);
process.exitCode = errors.length ? 1 : 0;
