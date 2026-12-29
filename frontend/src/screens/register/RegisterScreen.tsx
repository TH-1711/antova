import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { AuthCard } from '@/components/AuthCard';
import { Button } from '@/components/Button';
import { TextField } from '@/components/TextField';
import { api } from '@/lib/api';
import { signIn } from '@/lib/session';
import { useSubmit } from '@/lib/useSubmit';

export function RegisterScreen() {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    signIn(
      await api.register({
        fullName: String(form.get('fullName')),
        companyName: String(form.get('companyName')),
        email: String(form.get('email')),
        password: String(form.get('password')),
      }),
    );
  });
  return (
    <AuthCard
      title="Tạo tài khoản"
      footer={
        <>
          Đã có tài khoản?{' '}
          <Link to="/login" className="text-primary font-semibold underline">
            Đăng nhập
          </Link>
        </>
      }
    >
      <form onSubmit={onSubmit} className="grid gap-4">
        {error && <Alert>{error}</Alert>}
        <TextField label="Họ tên" name="fullName" autoComplete="name" maxLength={100} required error={fields.fullName} />
        <TextField
          label="Tên công ty"
          name="companyName"
          autoComplete="organization"
          maxLength={200}
          required
          error={fields.companyName}
        />
        <TextField label="Email" name="email" type="email" autoComplete="email" required error={fields.email} />
        <TextField
          label="Mật khẩu"
          name="password"
          type="password"
          autoComplete="new-password"
          minLength={8}
          maxLength={72}
          required
          hint="Ít nhất 8 ký tự."
          error={fields.password}
        />
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang tạo tài khoản…">
          Tạo tài khoản
        </Button>
      </form>
    </AuthCard>
  );
}
