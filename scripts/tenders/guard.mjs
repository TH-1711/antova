// Chặn nạp nhầm vào database dùng chung: backend trỏ sang máy khác thì phải nói rõ bằng --db-chung.

const LOCAL_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]']);
// pgjdbc lấy các tham số này đè lên host ghi trong URL.
const OVERRIDE = /[?&](host|pghost|service)=([^&]*)/i;

/** Host của URL database, hoặc null khi không đọc được. Không trả phần nào khác, vì URL có thể chứa mật khẩu. */
function hostOf(url) {
  const plain = url.replace(/^jdbc:/i, '');
  if (!/^postgres(ql)?:\/\//i.test(plain)) return null;
  try {
    return new URL(plain).hostname.toLowerCase() || null;
  } catch {
    return null;
  }
}

/** Tên nơi URL nối tới khi không chắc là máy này. null khi để trống hoặc là máy này. */
function remoteHost(url) {
  if (!url) return null;
  const override = OVERRIDE.exec(url);
  if (override) {
    const [, param, value] = override;
    const named = param.toLowerCase() !== 'service' && /^[\w.-]+$/.test(value);
    return named ? value : `không rõ host, URL có tham số ${param}`;
  }
  const host = hostOf(url);
  return LOCAL_HOSTS.has(host) ? null : (host ?? 'không đọc được host');
}

/** local: backend chạy bằng dev:local nên biến Neon bị bỏ, giống scripts/dev.mjs. */
export function checkDatabase(env, { local, sharedDb, log }) {
  const neon = remoteHost(env.ANTOVA_NEON_DB_URL);
  if (local && neon) {
    log(`[antova] Lưu ý: ANTOVA_NEON_DB_URL trỏ tới ${neon}. --local chỉ đúng khi backend đang chạy bằng npm run dev:local.`);
  }
  const names = ['SPRING_DATASOURCE_URL', ...(local ? [] : ['ANTOVA_NEON_DB_URL'])];
  for (const name of names) {
    const host = remoteHost(env[name]);
    if (!host) continue;
    if (!sharedDb) {
      throw new Error(
        `${name} trỏ tới database ở máy khác (${host}). Thêm --db-chung nếu đúng là muốn nạp vào đó. `
        + 'Chỉ dùng --local khi backend đang chạy bằng npm run dev:local.',
      );
    }
    log(`[antova] --db-chung: nạp vào database ở máy khác (${name}: ${host}).`);
  }
}
