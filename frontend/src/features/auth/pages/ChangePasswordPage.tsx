import { useState } from 'react';
import type { FormEvent } from 'react';
import { changePassword } from '@/features/auth/api.ts';

interface ChangePasswordPageProps {
  onDone: () => void;
  onCancel: () => void;
  // اجبار تغییر رمز موقت در اولین ورود؛ دکمه انصراف ندارد.
  forced?: boolean;
}

export default function ChangePasswordPage({ onDone, onCancel, forced }: ChangePasswordPageProps) {
  const [oldPassword, setOldPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState(false);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);

    if (newPassword.length < 6) {
      setError('رمز جدید باید حداقل ۶ کاراکتر باشد.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('تکرار رمز جدید با رمز جدید مطابقت ندارد.');
      return;
    }

    setLoading(true);
    try {
      await changePassword(oldPassword, newPassword);
      setSuccess(true);
      // پیام موفقیت را لحظه‌ای نشان می‌دهیم و بعد به خانه برمی‌گردیم.
      window.setTimeout(onDone, 1500);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'تغییر رمز ناموفق بود.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div>
      <h1 className="page-title">تغییر رمز عبور</h1>
      <p className="page-subtitle">
        {forced
          ? 'رمز شما موقت است؛ برای ادامه کار با برنامه، اول رمز تازه‌ای برای خودتان بگذارید. بعد از تغییر، با رمز تازه دوباره وارد شوید.'
          : 'رمز عبور حساب کاربری خود را تغییر دهید.'}
      </p>

      {success && (
        <p className="form-success">رمز عبور با موفقیت تغییر کرد؛ در حال بازگشت به صفحه خانه…</p>
      )}

      <form onSubmit={handleSubmit} className="form form-narrow">
        <label className="field">
          <span>رمز فعلی</span>
          <input
            type="password"
            dir="ltr"
            value={oldPassword}
            onChange={(e) => setOldPassword(e.target.value)}
            autoComplete="current-password"
            required
            disabled={loading || success}
          />
        </label>
        <label className="field">
          <span>رمز جدید</span>
          <input
            type="password"
            dir="ltr"
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            autoComplete="new-password"
            required
            disabled={loading || success}
          />
        </label>
        <label className="field">
          <span>تکرار رمز جدید</span>
          <input
            type="password"
            dir="ltr"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            autoComplete="new-password"
            required
            disabled={loading || success}
          />
        </label>

        {error && <p className="form-error">{error}</p>}

        <div className="form-actions">
          <button className="btn" type="submit" disabled={loading || success}>
            {loading ? 'در حال تغییر…' : 'تغییر رمز عبور'}
          </button>
          <button
            className="btn btn-outline"
            type="button"
            onClick={onCancel}
            disabled={loading || success}
          >
            انصراف
          </button>
        </div>
      </form>
    </div>
  );
}
