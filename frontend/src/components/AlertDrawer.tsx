import { useRef } from 'react';
import { Link } from 'react-router';
import { Button } from './Button';
import { Icon } from './Icon';

export type ShellAlert = { id: string; title: string; detail: string; to: string };

/** Nút Cảnh báo và khung danh sách mở bên phải. Dùng <dialog> nên Esc đóng và focus ở yên trong khung. */
export function AlertDrawer({ alerts }: { alerts: readonly ShellAlert[] }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const close = () => dialog.current?.close();
  return (
    <>
      <button
        type="button"
        onClick={() => dialog.current?.showModal()}
        aria-label={`Thông báo (${alerts.length})`}
        className="text-primary hover:bg-wash rounded-control flex min-h-11 min-w-11 items-center justify-center gap-1.5 px-2"
      >
        <Icon name="bell" />
        <span
          className={`grid size-6 place-items-center rounded-full text-xs font-bold ${alerts.length > 0 ? 'bg-warning text-surface' : 'bg-canvas text-muted'}`}
        >
          {alerts.length}
        </span>
      </button>
      <dialog
        ref={dialog}
        aria-labelledby="alert-title"
        className="bg-surface text-ink backdrop:bg-ink/30 shadow-panel m-0 ml-auto h-dvh max-h-none w-full max-w-sm overflow-y-auto p-4"
      >
        <div className="flex items-center justify-between gap-3">
          <h2 id="alert-title">Thông báo</h2>
          <Button onClick={close}>
            <Icon name="x" />
            Đóng
          </Button>
        </div>
        {alerts.length === 0 && <p className="text-muted mt-4">Chưa có thông báo nào.</p>}
        <ul className="mt-2 grid">
          {alerts.map((a) => (
            <li key={a.id} className="border-line border-b py-3">
              <Link to={a.to} onClick={close} className="hover:text-primary grid gap-0.5">
                <span className="font-semibold wrap-break-word">{a.title}</span>
                <span className="text-muted">{a.detail}</span>
              </Link>
            </li>
          ))}
        </ul>
      </dialog>
    </>
  );
}
