// Đo bộ chấm trên seed/do_luong. Chỉ in số đo, không có ngưỡng đạt hay đỏ, không gọi mô hình.
import { readFileSync, rmSync } from 'node:fs';
import { at, fail, loadEnv, mavenCommand, run } from './lib.mjs';

const report = at('backend/target/do-luong.txt');
rmSync(report, { force: true });

const { code, output } = await run(mavenCommand('-o', '-q', 'test', '-Dtest=ScorerBench'), { env: loadEnv() });
if (code !== 0) fail(`Không chạy được bộ đo:\n${output}`);
console.log(readFileSync(report, 'utf8'));
