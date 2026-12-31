// Cảnh báo file, hàm quá dài. Kiểm golden ref đang gỡ, gắn lại bằng rules/golden.mjs.
import { MAX } from './rules/limits.mjs';
import { listFiles, measure } from './rules/measure.mjs';

const LABELS = { fileLines: 'số dòng của file', functionLines: 'số dòng của hàm', complexity: 'độ phức tạp' };

function exceeded(measures, limits, limitName) {
  return measures.flatMap((m) => Object.keys(LABELS).filter((key) => m[key] > limits[key]).map((key) => (
    `${m.file}:${m.line}: ${m.name ? `${m.name}: ` : ''}${LABELS[key]} là ${m[key]}, ${limitName} ${limits[key]}`
  )));
}

const files = await listFiles();
const measures = await measure(files);

for (const text of exceeded(measures, MAX, 'trần')) console.log(`CẢNH BÁO  ${text}`);
