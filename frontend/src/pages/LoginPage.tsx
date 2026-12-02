import { useState } from 'react';
import type { FormEvent } from 'react';
import { login } from '../api.ts';
import type { AuthUser } from '../types.ts';

interface LoginPageProps {
  onLogin: (user: AuthUser) => void;
}

export default function LoginPage({ onLogin }: LoginPageProps) {
  const [mobile, setMobile] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const user = await login(mobile.trim(), password);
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
            <span>شماره موبایل</span>
            <input
              type="tel"
              dir="ltr"
              value={mobile}
              onChange={(e) => setMobile(e.target.value)}
              placeholder="09120000001"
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

        <div className="demo-hint">
          <strong>ورود نمایشی:</strong> موبایل{' '}
          <code dir="ltr">09120000001</code> با رمز عبور{' '}
          <code dir="ltr">123456</code>
          <br />
          (رمز پیش‌فرض کاربران نمونه؛ پس از ورود آن را تغییر دهید.)
        </div>
      </div>
    </div>
  );
}
