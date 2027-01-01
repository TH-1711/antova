import { useState } from 'react';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';

export function InviteCodePanel({ code }: { code: string }) {
  const [notice, setNotice] = useState('');
  // Chia nhóm cho dễ đọc. Máy chủ bỏ qua gạch nối khi nhận mã.
  const shown = code.match(/.{1,5}/g)?.join('-') ?? code;

  async function copy() {
    try {
      await navigator.clipboard.writeText(shown);
      setNotice('Đã chép mã mời.');
    } catch {
      setNotice('Không chép được. Hãy bôi đen mã rồi chép tay.');
    }
  }

  return (
    <Panel title="Mã mời" icon="building">
      <div className="grid justify-items-start gap-3">
        <p className="text-muted max-w-prose">
          Người đăng ký bằng mã này sẽ vào công ty của bạn với vai trò nhân viên. Chỉ gửi cho người trong công ty.
        </p>
        <p className="text-xl font-semibold tracking-wide break-all tabular-nums">{shown}</p>
        <Button onClick={copy}>Chép mã</Button>
        <p aria-live="polite" className="text-muted text-sm">
          {notice}
        </p>
      </div>
    </Panel>
  );
}
