import type { ReactNode } from 'react';
import logo from '@/assets/antova-on-light.svg';
import background from '@/assets/login-bg.jpg';

type Props = { title: string; footer: ReactNode; children: ReactNode };

/** Lời giới thiệu theo trang đầu bản thuyết minh MVP của nhóm. */
function Cover() {
  return (
    <section className="hidden justify-items-start gap-3 lg:grid">
      <img src={logo} alt="" className="h-16" />
      <p className="text-navy text-2xl font-bold">Hệ thống hỗ trợ quản lý thầu theo đa tác tử</p>
      <p className="text-muted">
        Hỗ trợ nhà thầu xác định đúng khả năng đáp ứng và chứng minh khả năng đó bằng bộ hồ sơ đầy đủ, chính xác, nhất
        quán.
      </p>
    </section>
  );
}

/** Khung chung của đăng nhập và đăng ký. Màn rộng có ảnh nền, nội dung nằm bên trái để không che tòa nhà. */
export function AuthCard({ title, footer, children }: Props) {
  return (
    <main className="relative isolate grid min-h-dvh p-3 lg:p-8">
      <img
        src={background}
        alt=""
        loading="lazy"
        className="absolute inset-0 -z-10 hidden size-full object-cover object-right lg:block"
      />
      <div className="grid content-center justify-items-center lg:w-1/2">
        <div className="grid w-full max-w-md gap-6">
          <Cover />
          <img src={logo} alt="ANTOVA" className="h-10 justify-self-center lg:hidden" />
          <div className="rounded-panel border-line bg-surface border p-6 sm:p-8">
            <h1 className="mb-6">{title}</h1>
            {children}
            <p className="text-muted mt-4 text-center">{footer}</p>
          </div>
        </div>
      </div>
    </main>
  );
}
