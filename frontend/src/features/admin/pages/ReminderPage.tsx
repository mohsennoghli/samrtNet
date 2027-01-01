import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  getAppSettings,
  getEmailSettings,
  getReminderSettings,
  listNotificationLogs,
  runRemindersNow,
  sendReminderTest,
  updateAppSettings,
  updateEmailSettings,
  updateReminderSettings,
} from '@/features/admin/api.ts';
import type {
  EmailSecurityMode,
  EmailSettings,
  NotificationLogItem,
  NotificationStatus,
  RecipientMode,
  ReminderChannel,
  ReminderSettings,
} from '@/features/admin/types.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { setCachedPublicBaseUrl } from '@/shared/lib/qr.ts';
import { notificationTone } from '@/shared/lib/status.ts';

// یادآوری سررسید برنامه‌های نت برنامه‌ای با پیامک و ایمیل (فقط مدیر سیستم).
// زمان‌بند روزانه در ساعت تنظیم‌شده برنامه‌ها را بررسی می‌کند؛ در حالت تست
// پیام فقط در لاگ ثبت می‌شود و ارسال واقعی انجام نمی‌شود.

const DAY_OPTIONS = [30, 14, 7, 3, 1, 0];

const STATUS_LABELS: Record<NotificationStatus, string> = {
  SENT: 'ارسال شد',
  FAILED: 'ناموفق',
  NOT_CONFIGURED: 'پیکربندی نشده',
  DRY_RUN: 'حالت تست',
  SKIPPED: 'رد شد',
};

function triggerLabel(triggerKey: string): string {
  if (triggerKey === 'TEST') return 'آزمایشی';
  if (triggerKey.startsWith('OVERDUE')) return 'عقب‌افتاده';
  if (triggerKey === 'D0') return 'روز سررسید';
  if (triggerKey.startsWith('D')) return `${triggerKey.slice(1)} روز قبل`;
  return triggerKey;
}

export default function ReminderPage() {
  const [settings, setSettings] = useState<ReminderSettings | null>(null);
  const [logs, setLogs] = useState<NotificationLogItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [note, setNote] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [emailSettings, setEmailSettings] = useState<EmailSettings | null>(null);
  const [emailPassword, setEmailPassword] = useState('');
  const [savingEmail, setSavingEmail] = useState(false);
  const [publicBaseUrl, setPublicBaseUrl] = useState('');
  const [savingPublicUrl, setSavingPublicUrl] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [loadedSettings, loadedLogs, loadedEmail, loadedApp] =
        await Promise.all([
          getReminderSettings(),
          listNotificationLogs(50),
          getEmailSettings(),
          getAppSettings(),
        ]);
      setSettings(loadedSettings);
      setEmailSettings(loadedEmail);
      setPublicBaseUrl(loadedApp.publicBaseUrl);
      setEmailPassword('');
      setLogs(loadedLogs);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'دریافت تنظیمات یادآوری ناموفق بود');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  function patch(partial: Partial<ReminderSettings>) {
    setSettings((prev) => (prev ? { ...prev, ...partial } : prev));
  }

  function toggleDay(day: number) {
    if (!settings) return;
    const days = settings.daysBefore.includes(day)
      ? settings.daysBefore.filter((d) => d !== day)
      : [...settings.daysBefore, day].sort((a, b) => b - a);
    patch({ daysBefore: days });
  }

  async function handleSave(event: FormEvent) {
    event.preventDefault();
    if (!settings) return;
    if (settings.daysBefore.length === 0) {
      setFormError('دست‌کم یک روز قبل از سررسید را انتخاب کنید.');
      return;
    }
    setSaving(true);
    setFormError(null);
    setNote(null);
    try {
      const saved = await updateReminderSettings({
        enabled: settings.enabled,
        channel: settings.channel,
        daysBefore: settings.daysBefore,
        sendTime: settings.sendTime,
        recipientMode: settings.recipientMode,
        overdueRepeatDays: settings.overdueRepeatDays,
        messageTemplate: settings.messageTemplate,
        dryRun: settings.dryRun,
      });
      setSettings(saved);
      setNote('تنظیمات یادآوری ذخیره شد.');
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'ذخیره تنظیمات ناموفق بود');
    } finally {
      setSaving(false);
    }
  }

  async function handleTest() {
    setBusyAction('test');
    setNote(null);
    setFormError(null);
    try {
      const result = await sendReminderTest();
      const summary = result.logs
        .map((l) => `${l.channel === 'SMS' ? 'پیامک' : 'ایمیل'}: ${STATUS_LABELS[l.status]}`)
        .join('، ');
      setNote(`پیام آزمایشی برای شما ساخته شد (${summary}).`);
      setLogs(await listNotificationLogs(50));
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'ارسال آزمایشی ناموفق بود');
    } finally {
      setBusyAction(null);
    }
  }

  async function handleRunNow() {
    setBusyAction('run');
    setNote(null);
    setFormError(null);
    try {
      const result = await runRemindersNow();
      setNote(
        result.enabled
          ? `بررسی انجام شد: ${result.plansChecked} برنامه نوبت یادآوری داشت، ` +
              `${result.remindersCreated} یادآوری ثبت شد ` +
              `(ارسال واقعی ${result.sent}، حالت تست ${result.dryRun}، ` +
              `پیکربندی نشده ${result.notConfigured}، ناموفق ${result.failed}، ` +
              `ردشده ${result.skipped}، تکراری ${result.duplicatesSkipped}).`
          : 'یادآوری سررسید غیرفعال است؛ چیزی ارسال نشد.',
      );
      setLogs(await listNotificationLogs(50));
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'بررسی یادآوری‌ها ناموفق بود');
    } finally {
      setBusyAction(null);
    }
  }

  function patchEmail(partial: Partial<EmailSettings>) {
    setEmailSettings((prev) => (prev ? { ...prev, ...partial } : prev));
  }

  async function handleSaveEmail(event: FormEvent) {
    event.preventDefault();
    if (!emailSettings) return;
    setSavingEmail(true);
    setFormError(null);
    setNote(null);
    try {
      const saved = await updateEmailSettings({
        host: emailSettings.host.trim(),
        port: emailSettings.port,
        username: emailSettings.username.trim(),
        password: emailPassword,
        mailFrom: emailSettings.mailFrom.trim(),
        securityMode: emailSettings.securityMode,
      });
      setEmailSettings(saved);
      setEmailPassword('');
      setSettings((prev) =>
        prev ? { ...prev, emailConfigured: saved.configured } : prev,
      );
      setNote(
        saved.configured
          ? 'تنظیم سرور ایمیل ذخیره شد. حالا حالت تست را خاموش و «ارسال آزمایشی به من» را بزنید.'
          : 'تنظیم سرور ایمیل پاک شد و سرور ایمیل پیکربندی نشده است.',
      );
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'ذخیره تنظیم سرور ایمیل ناموفق بود');
    } finally {
      setSavingEmail(false);
    }
  }

  async function handleSavePublicUrl(event: FormEvent) {
    event.preventDefault();
    setSavingPublicUrl(true);
    setFormError(null);
    setNote(null);
    try {
      const saved = await updateAppSettings({
        publicBaseUrl: publicBaseUrl.trim(),
      });
      setPublicBaseUrl(saved.publicBaseUrl);
      setCachedPublicBaseUrl(saved.publicBaseUrl);
      setNote(
        saved.publicBaseUrl
          ? 'آدرس عمومی برنامه ذخیره شد؛ QR برچسب‌های تازه با همین آدرس ساخته می‌شود و روی گوشی باز می‌شود.'
          : 'آدرس عمومی برنامه پاک شد؛ QR با آدرس فعلی مرورگر ساخته می‌شود.',
      );
    } catch (err) {
      setFormError(
        err instanceof Error ? err.message : 'ذخیره آدرس عمومی برنامه ناموفق بود',
      );
    } finally {
      setSavingPublicUrl(false);
    }
  }

  return (
    <div className="container">
      <h1 className="page-title">یادآوری سررسید</h1>
      <p className="page-subtitle">
        وقتی سررسید برنامه‌های نت برنامه‌ای نزدیک شود یا بگذرد، برای مسئول تجهیز
        و سرپرست نت پیامک یا ایمیل ارسال می‌شود.
      </p>

      {loading && <p className="loading">در حال دریافت تنظیمات یادآوری…</p>}
      {error && (
        <div className="error-box">
          <p>{error}</p>
          <p className="form-note">این صفحه فقط برای مدیر سیستم است.</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && settings && (
        <>
          <div className="stats-strip">
            <div className="stat-card">
              <span className="stat-value">
                {settings.smsConfigured ? 'پیکربندی شده' : 'پیکربندی نشده'}
              </span>
              <span className="stat-label">پنل پیامک (کاوه‌نگار)</span>
            </div>
            <div className="stat-card">
              <span className="stat-value">
                {settings.emailConfigured ? 'پیکربندی شده' : 'پیکربندی نشده'}
              </span>
              <span className="stat-label">سرور ایمیل (SMTP)</span>
            </div>
            <div className={`stat-card${settings.dryRun ? ' stat-alert' : ''}`}>
              <span className="stat-value">{settings.dryRun ? 'روشن' : 'خاموش'}</span>
              <span className="stat-label">حالت تست (بدون ارسال واقعی)</span>
            </div>
          </div>

          {note && <p className="form-success">{note}</p>}
          {formError && <p className="form-error">{formError}</p>}

          <form className="form" onSubmit={handleSave}>
            <div className="form-grid">
              <label className="field">
                <span>یادآوری فعال باشد</span>
                <select
                  value={settings.enabled ? 'yes' : 'no'}
                  onChange={(e) => patch({ enabled: e.target.value === 'yes' })}
                >
                  <option value="yes">بله</option>
                  <option value="no">خیر</option>
                </select>
              </label>
              <label className="field">
                <span>کانال ارسال</span>
                <select
                  value={settings.channel}
                  onChange={(e) => patch({ channel: e.target.value as ReminderChannel })}
                >
                  <option value="BOTH">پیامک و ایمیل</option>
                  <option value="SMS">فقط پیامک</option>
                  <option value="EMAIL">فقط ایمیل</option>
                </select>
              </label>
              <label className="field">
                <span>گیرنده یادآوری</span>
                <select
                  value={settings.recipientMode}
                  onChange={(e) =>
                    patch({ recipientMode: e.target.value as RecipientMode })
                  }
                >
                  <option value="BOTH">مسئول تجهیز و سرپرست نت</option>
                  <option value="RESPONSIBLE">فقط مسئول تجهیز</option>
                  <option value="SUPERVISOR">فقط سرپرست نت</option>
                </select>
              </label>
              <label className="field">
                <span>ساعت ارسال روزانه</span>
                <input
                  type="time"
                  value={settings.sendTime}
                  onChange={(e) => patch({ sendTime: e.target.value })}
                  required
                />
              </label>
              <label className="field">
                <span>تکرار یادآوری عقب‌افتاده (هر چند روز؛ ۰ یعنی خاموش)</span>
                <input
                  type="number"
                  min={0}
                  max={365}
                  value={settings.overdueRepeatDays}
                  onChange={(e) =>
                    patch({ overdueRepeatDays: Number(e.target.value) || 0 })
                  }
                />
              </label>
              <label className="field">
                <span>حالت تست (پیام فقط ثبت شود، ارسال واقعی نشود)</span>
                <select
                  value={settings.dryRun ? 'yes' : 'no'}
                  onChange={(e) => patch({ dryRun: e.target.value === 'yes' })}
                >
                  <option value="yes">روشن — ارسال واقعی انجام نشود</option>
                  <option value="no">خاموش — ارسال واقعی انجام شود</option>
                </select>
              </label>
            </div>

            <div className="field">
              <span>روزهای قبل از سررسید</span>
              <div className="chip-row" role="group" aria-label="روزهای قبل از سررسید">
                {DAY_OPTIONS.map((day) => (
                  <button
                    key={day}
                    type="button"
                    className={`chip${settings.daysBefore.includes(day) ? ' active' : ''}`}
                    onClick={() => toggleDay(day)}
                    aria-pressed={settings.daysBefore.includes(day)}
                  >
                    {day === 0 ? 'روز سررسید' : `${day} روز قبل`}
                  </button>
                ))}
              </div>
            </div>

            <label className="field">
              <span>قالب پیام</span>
              <textarea
                rows={3}
                value={settings.messageTemplate}
                onChange={(e) => patch({ messageTemplate: e.target.value })}
                required
              />
            </label>
            <p className="form-note">
              متغیرهای قالب: {'{equipment}'} نام تجهیز، {'{code}'} کد تجهیز،{' '}
              {'{location}'} بخش، {'{dueDate}'} تاریخ سررسید شمسی، {'{daysLeft}'}{' '}
              روزهای مانده، {'{responsible}'} نام مسئول تجهیز.
            </p>

            <div className="chip-row">
              <button type="submit" className="btn btn-gold" disabled={saving}>
                {saving ? 'در حال ذخیره…' : 'ذخیره تنظیمات'}
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleTest}
                disabled={busyAction !== null}
              >
                {busyAction === 'test' ? 'در حال ارسال…' : 'ارسال آزمایشی به من'}
              </button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={handleRunNow}
                disabled={busyAction !== null}
              >
                {busyAction === 'run' ? 'در حال بررسی…' : 'بررسی و ارسال الان'}
              </button>
            </div>
          </form>


          {emailSettings && (
            <form className="form" onSubmit={handleSaveEmail}>
              <h2 className="page-title" style={{ marginTop: '2rem' }}>
                تنظیم سرور ایمیل
              </h2>
              <p className="form-note">
                مشخصات سرور ایمیل (SMTP) همین‌جا داخل برنامه ذخیره می‌شود و نیازی
                به فایل .env یا متغیر محیطی نیست. برای جیمیل: هاست{' '}
                <span dir="ltr">smtp.gmail.com</span>، پورت 587، حالت امنیتی
                STARTTLS و به‌جای رمز اصلی، «رمز برنامه» جیمیل را وارد کنید.
                رمز ذخیره‌شده دوباره نشان داده نمی‌شود؛ خالی گذاشتنش یعنی همان
                رمز قبلی بماند.
              </p>
              <div className="form-grid">
                <label className="field">
                  <span>هاست سرور ایمیل</span>
                  <input
                    dir="ltr"
                    value={emailSettings.host}
                    onChange={(e) => patchEmail({ host: e.target.value })}
                    placeholder="smtp.gmail.com"
                  />
                </label>
                <label className="field">
                  <span>پورت</span>
                  <input
                    dir="ltr"
                    type="number"
                    min={1}
                    max={65535}
                    value={emailSettings.port}
                    onChange={(e) =>
                      patchEmail({ port: Number(e.target.value) || 587 })
                    }
                    required
                  />
                </label>
                <label className="field">
                  <span>نام کاربری (ایمیل)</span>
                  <input
                    dir="ltr"
                    type="email"
                    value={emailSettings.username}
                    onChange={(e) => patchEmail({ username: e.target.value })}
                    placeholder="you@gmail.com"
                  />
                </label>
                <label className="field">
                  <span>
                    رمز{emailSettings.passwordSet ? ' (ثبت شده است؛ خالی یعنی همان بماند)' : ''}
                  </span>
                  <input
                    dir="ltr"
                    type="password"
                    autoComplete="new-password"
                    value={emailPassword}
                    onChange={(e) => setEmailPassword(e.target.value)}
                    placeholder={emailSettings.passwordSet ? '••••••••' : 'رمز برنامه جیمیل'}
                  />
                </label>
                <label className="field">
                  <span>ایمیل فرستنده</span>
                  <input
                    dir="ltr"
                    type="email"
                    value={emailSettings.mailFrom}
                    onChange={(e) => patchEmail({ mailFrom: e.target.value })}
                    placeholder="you@gmail.com"
                  />
                </label>
                <label className="field">
                  <span>حالت امنیتی</span>
                  <select
                    value={emailSettings.securityMode}
                    onChange={(e) =>
                      patchEmail({
                        securityMode: e.target.value as EmailSecurityMode,
                      })
                    }
                  >
                    <option value="STARTTLS">STARTTLS (پورت 587)</option>
                    <option value="SSL">SSL (پورت 465)</option>
                    <option value="NONE">بدون رمزنگاری</option>
                  </select>
                </label>
              </div>
              <div className="chip-row">
                <button type="submit" className="btn btn-gold" disabled={savingEmail}>
                  {savingEmail ? 'در حال ذخیره…' : 'ذخیره سرور ایمیل'}
                </button>
                <button
                  type="button"
                  className="btn btn-outline"
                  onClick={handleTest}
                  disabled={busyAction !== null}
                >
                  {busyAction === 'test' ? 'در حال ارسال…' : 'ارسال آزمایشی به من'}
                </button>
              </div>
            </form>
          )}

          <form className="form" onSubmit={handleSavePublicUrl}>
            <h2 className="page-title" style={{ marginTop: '2rem' }}>
              آدرس عمومی برنامه (برای QR برچسب دستگاه)
            </h2>
            <p className="form-note">
              لینک داخل QR برچسب دستگاه با این آدرس ساخته می‌شود تا اسکن با
              گوشی پرونده دستگاه را باز کند. آی‌پی شبکه محلی سرور یا دامنه
              داخلی بیمارستان را وارد کنید؛ مثلاً{' '}
              <span dir="ltr">http://192.168.1.10:5173</span>. آدرس localhost
              روی گوشی باز نمی‌شود و پذیرفته نیست. خالی گذاشتن یعنی QR با
              آدرس فعلی مرورگر هنگام چاپ برچسب ساخته شود.
            </p>
            <div className="form-grid">
              <label className="field">
                <span>آدرس عمومی برنامه</span>
                <input
                  dir="ltr"
                  value={publicBaseUrl}
                  onChange={(e) => setPublicBaseUrl(e.target.value)}
                  placeholder="http://192.168.1.10:5173"
                />
              </label>
            </div>
            <div className="chip-row">
              <button type="submit" className="btn btn-gold" disabled={savingPublicUrl}>
                {savingPublicUrl ? 'در حال ذخیره…' : 'ذخیره آدرس عمومی'}
              </button>
            </div>
          </form>

          <h2 className="page-title" style={{ marginTop: '2rem' }}>
            آخرین ارسال‌ها
          </h2>
          {logs.length === 0 ? (
            <p className="empty-note">هنوز یادآوری‌ای ثبت نشده است.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>زمان</th>
                    <th>تجهیز</th>
                    <th>نوبت</th>
                    <th>گیرنده</th>
                    <th>کانال</th>
                    <th>وضعیت</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map((entry) => (
                    <tr key={entry.id}>
                      <td dir="ltr">
                        {entry.createdAt
                          ? entry.createdAt.replace('T', ' ').slice(0, 16)
                          : '—'}
                      </td>
                      <td>
                        {entry.equipmentName
                          ? `${entry.equipmentName} (${entry.equipmentCode ?? ''})`
                          : 'پیام آزمایشی'}
                      </td>
                      <td>{triggerLabel(entry.triggerKey)}</td>
                      <td>
                        {entry.recipientName ?? '—'}
                        {entry.destination ? (
                          <span dir="ltr"> — {entry.destination}</span>
                        ) : null}
                      </td>
                      <td>{entry.channel === 'SMS' ? 'پیامک' : 'ایمیل'}</td>
                      <td>
                        <StatusBadge
                          tone={notificationTone(entry.status)}
                          label={STATUS_LABELS[entry.status]}
                        />
                        {entry.errorMessage && (
                          <div className="form-note">{entry.errorMessage}</div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </div>
  );
}
