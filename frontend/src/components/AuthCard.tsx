import type { ReactNode } from 'react';
import { Brand } from '@/components/Brand';

type Props = { title: string; footer: ReactNode; children: ReactNode };

/** Khung chung của đăng nhập và đăng ký. */
export function AuthCard({ title, footer, children }: Props) {
  return (
    <main className="grid min-h-dvh place-items-center p-4">
      <div className="grid w-full max-w-md gap-6">
        <div className="justify-self-center">
          <Brand />
        </div>
        <div className="rounded-panel bg-surface p-6 sm:p-8">
          <h1 className="mb-6">{title}</h1>
          {children}
        </div>
        <p className="text-muted text-center">{footer}</p>
      </div>
    </main>
  );
}
