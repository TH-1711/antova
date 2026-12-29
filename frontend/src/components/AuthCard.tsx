import type { ReactNode } from 'react';
import logo from '@/assets/antova-on-light.svg';

type Props = { title: string; footer: ReactNode; children: ReactNode };

/** Khung chung của đăng nhập và đăng ký. */
export function AuthCard({ title, footer, children }: Props) {
  return (
    <main className="grid min-h-dvh place-items-center p-4">
      <div className="grid w-full max-w-md gap-6">
        <img src={logo} alt="ANTOVA" className="h-10 justify-self-center" />
        <div className="rounded-panel border-line bg-surface border p-6 sm:p-8">
          <h1 className="mb-6">{title}</h1>
          {children}
        </div>
        <p className="text-muted text-center">{footer}</p>
      </div>
    </main>
  );
}
