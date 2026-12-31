import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { AuthCard } from '@/components/AuthCard';
import { Button } from '@/components/Button';
import { TextField } from '@/components/TextField';
import { api } from '@/lib/api';
import { signIn, useSessionNotice, type SessionNotice } from '@/lib/session';
import { useSubmit } from '@/lib/useSubmit';

const NOTICES: Record<SessionNotice, string> = {
  expired: 'Phiên đăng nhập đã hết hạn. Đăng nhập lại để tiếp tục.',
  otherDevicesActive:
    'Đã đăng xuất trên máy này, nhưng chưa đăng xuất được các thiết bị khác. Đăng nhập rồi đăng xuất lại để thử lần nữa.',
};

export function LoginScreen() {
  const notice = useSessionNotice();
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    signIn(await api.login({ email: String(form.get('email')), password: String(form.get('password')) }));
  });
  return (
    <AuthCard
      title="Đăng nhập"
      footer={
        <>
          Chưa có tài khoản?{' '}
          <Link to="/register" className="text-primary font-semibold underline">
            Đăng ký
          </Link>
        </>
      }
    >
      <form onSubmit={onSubmit} className="grid gap-4">
        {error ? (
          <Alert>{error}</Alert>
        ) : (
          notice && <Alert>{NOTICES[notice]}</Alert>
        )}
        <TextField label="Email" name="email" type="email" autoComplete="email" required error={fields.email} />
        <TextField
          label="Mật khẩu"
          name="password"
          type="password"
          autoComplete="current-password"
          required
          error={fields.password}
        />
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang đăng nhập…">
          Đăng nhập
        </Button>
      </form>
    </AuthCard>
  );
}
