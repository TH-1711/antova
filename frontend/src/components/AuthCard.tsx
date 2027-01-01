import type { ReactNode } from 'react';
import logo from '@/assets/antova-on-light.svg';

type Props = { title: string; footer: ReactNode; children: ReactNode };

/** Vẽ đơn giản một tòa nhà kính. Thay bằng ảnh thật khi nhóm gửi file. */
function Tower() {
  const floors = Array.from({ length: 14 }, (_, i) => 70 + i * 18);
  return (
    <svg aria-hidden="true" viewBox="0 0 200 330" className="h-full max-h-96 w-auto">
      <path d="M40 330V70C60 30 140 30 160 70v260z" className="fill-primary" />
      <path d="M100 40c30 2 50 12 60 30v260h-60z" className="fill-navy" />
      <path d="M96 8h8v34h-8z" className="fill-navy" />
      {floors.map((y) => (
        <path key={y} d={`M40 ${y}h120v5H40z`} className="fill-surface opacity-60" />
      ))}
      <path d="M8 330v-90h32v90zM160 330V200h32v130z" className="fill-sky opacity-40" />
    </svg>
  );
}

/** Bìa theo trang đầu bản thuyết minh MVP của nhóm. */
function Cover() {
  return (
    <section className="rounded-panel bg-wash hidden grid-cols-[1.3fr_1fr] items-end gap-4 overflow-hidden lg:grid">
      <div className="grid grid-rows-[auto_1fr] gap-4 self-stretch p-10">
        <p className="border-line bg-surface text-navy justify-self-start rounded-full border px-4 py-1 text-sm font-semibold">
          ANTOVA43 · VNPT AI Hackathon 2026 · Đề 06
        </p>
        <div className="grid content-center gap-4">
          <img src={logo} alt="" className="h-20 justify-self-start" />
          <p className="text-navy text-3xl/snug font-bold">
            Hệ thống hỗ trợ
            <br />
            quản lý thầu theo đa tác tử
          </p>
        <p className="text-muted">
          Hỗ trợ nhà thầu xác định đúng khả năng đáp ứng và chứng minh khả năng đó bằng bộ hồ sơ đầy đủ, chính xác,
          nhất quán.
        </p>
        </div>
      </div>
      <Tower />
    </section>
  );
}

/** Khung chung của đăng nhập và đăng ký. Màn rộng có thêm bìa bên trái. */
export function AuthCard({ title, footer, children }: Props) {
  return (
    <main className="grid min-h-dvh gap-4 p-3 lg:grid-cols-[1.5fr_1fr] lg:p-4">
      <Cover />
      <div className="grid content-center justify-items-center">
        <div className="grid w-full max-w-md gap-6">
          <img src={logo} alt="ANTOVA" className="h-10 justify-self-center lg:hidden" />
          <div className="rounded-panel border-line bg-surface border p-6 sm:p-8">
            <h1 className="mb-6">{title}</h1>
            {children}
          </div>
          <p className="text-muted text-center">{footer}</p>
        </div>
      </div>
    </main>
  );
}
