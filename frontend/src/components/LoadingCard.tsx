import { Panel } from '@/components/Panel';

/** Đang tải cả một khối của màn hình: thẻ trắng nói đang tải gì. */
export function LoadingCard({ children }: { children: string }) {
  return (
    <Panel>
      <p role="status" className="text-muted py-8 text-center">
        {children}
      </p>
    </Panel>
  );
}
