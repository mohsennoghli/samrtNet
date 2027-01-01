import { useState } from 'react';
import type { FormEvent } from 'react';
import { login } from '@/features/auth/api.ts';
import type { AuthUser } from '@/features/admin/types.ts';

interface LoginPageProps {
  onLogin: (user: AuthUser) => void;
  onOpenFieldOffline?: () => void;
}

export default function LoginPage({ onLogin, onOpenFieldOffline }: LoginPageProps) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const user = await login(username.trim(), password);
      onLogin(user);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ورود ناموفق بود.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-wrap">
      <div className="auth-card">
        <div className="auth-logo">
          <span className="logo-mark">◆</span> نگهدار سلامت
        </div>
        <h1 className="auth-title">ورود به سامانه</h1>
        <p className="auth-subtitle">
          سامانه نگهداری و تعمیرات تجهیزات بیمارستانی
        </p>

        <form onSubmit={handleSubmit} className="form">
          <label className="field">
            <span>نام کاربری</span>
            <input
              type="text"
              dir="ltr"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="admin"
              autoComplete="username"
              required
            />
          </label>
          <label className="field">
            <span>رمز عبور</span>
            <input
              type="password"
              dir="ltr"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="رمز عبور"
              autoComplete="current-password"
              required
            />
          </label>

          {error && <p className="form-error">{error}</p>}

          <button className="btn btn-block" type="submit" disabled={loading}>
            {loading ? 'در حال ورود…' : 'ورود'}
          </button>
        </form>
        {onOpenFieldOffline && (
          <p style={{ textAlign: 'center', marginTop: 16 }}>
            <button type="button" className="btn btn-outline" onClick={onOpenFieldOffline}>
              حالت میدانی آفلاین (بیمارستان صحرایی) ـ بدون شبکه
            </button>
          </p>
        )}

        <div className="demo-hint">
          <strong>ورود نمایشی:</strong> نام کاربری{' '}
          <code dir="ltr">admin</code> با رمز عبور{' '}
          <code dir="ltr">123456</code>
          <br />
          (رمز پیش‌فرض کاربران نمونه؛ پس از ورود آن را تغییر دهید.)
        </div>
      </div>
    </div>
  );
}
