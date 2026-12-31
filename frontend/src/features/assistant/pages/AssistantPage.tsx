// صفحه اختصاصی «دستیار چتی» — همان کارهای برنامه با جمله فارسی.
// رابط قبلی (منو و صفحه‌ها) سر جایش است؛ این صفحه فقط یک راه متنی اضافه است.
// گام ۱۸: ساخت دستگاه/کاربر، تخصیص، تبدیل/رد درخواست و ویرایش رکورد
// با پیش‌نمایش و تأیید؛ سابقه تغییر اقدام‌های مهم پایین صفحه دیده می‌شود.
import { useCallback, useEffect, useState } from 'react';
import { getAssistantHistory } from '@/features/assistant/api.ts';
import AssistantConversation, {
  type AssistantNavigation,
} from '@/features/assistant/components/AssistantConversation.tsx';
import Icon from '@/shared/components/icons.tsx';
import type { AssistantHistoryItem } from '@/features/assistant/types.ts';

function formatDateTime(value: string): string {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat('fa-IR', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

export default function AssistantPage({
  navigation,
}: {
  navigation: AssistantNavigation;
}) {
  const [history, setHistory] = useState<AssistantHistoryItem[]>([]);
  const [historyError, setHistoryError] = useState<string | null>(null);
  const [loadingHistory, setLoadingHistory] = useState(false);

  const loadHistory = useCallback(() => {
    setLoadingHistory(true);
    getAssistantHistory()
      .then((items) => {
        setHistory(items);
        setHistoryError(null);
      })
      .catch((err: unknown) => {
        setHistoryError(
          err instanceof Error ? err.message : 'دریافت سابقه تغییر ناموفق بود.',
        );
      })
      .finally(() => setLoadingHistory(false));
  }, []);

  useEffect(loadHistory, [loadHistory]);

  return (
    <div className="assistant-page">
      <header className="assistant-page-head">
        <div className="assistant-avatar assistant-page-avatar">
          <Icon name="chat" />
        </div>
        <div>
          <h1 className="page-title">دستیار چتی</h1>
          <p className="page-subtitle">
            با تایپ یا دکمه میکروفون، یک جمله فارسی بگو چه کاری انجام شود:
            حکم کار، ساخت دستگاه و کاربر، تخصیص دستور کار، تبدیل یا رد
            درخواست با شماره و ویرایش رکورد. اقدام مهم اول پیش‌نمایش
            می‌شود و تا «تایید کن» نگویی اجرا نمی‌شود؛ اگر چیزی مبهم یا
            ناقص باشد می‌پرسم و حدس نمی‌زنم. متن صدا قبل از اجرا در کادر
            نوشته می‌شود تا بررسی و در صورت نیاز اصلاحش کنی.
          </p>
        </div>
      </header>

      <section className="assistant-page-card" aria-label="گفت‌وگو با دستیار چتی">
        <AssistantConversation navigation={navigation} />
      </section>

      <p className="assistant-page-note">
        نمونه فرمان‌ها: «دستگاه جدید بساز: نام مانیتور تست، دسته
        مانیتورینگ، محل ICU، سازنده Philips، مدل MX500، سریال SN-123» —
        «کاربر جدید بساز: نام رضا احمدی، نام کاربری reza.ahmadi، نقش
        تکنسین، بخش ICU، تلفن 09123456789» (رمز در چت نشان داده
        نمی‌شود) — «دستور کار WO-0007 رو به محمد کریمی تخصیص بده» —
        «درخواست REQ-0001 رو با اولویت بالا به دستور کار تبدیل کن» —
        «محل مانیتور علائم حیاتی رو به CCU تغییر بده» — «همون رو شروع
        کن». حذف و رمز عبور از چت انجام نمی‌شود. فرمان صوتی دو حالت
        دارد: «آفلاین محلی» روی همین سرور و بدون اینترنت، و «مرورگر»
        که معمولاً اینترنت می‌خواهد؛ هر دو به اجازه میکروفون نیاز دارند.
      </p>

      <section className="detail-section" aria-label="سابقه تغییر دستیار چتی">
        <div className="assistant-history-head">
          <h2>سابقه تغییر اقدام‌های مهم دستیار</h2>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={loadHistory}
            disabled={loadingHistory}
          >
            {loadingHistory ? 'در حال دریافت…' : 'به‌روزرسانی سابقه'}
          </button>
        </div>
        {historyError && <p className="form-error">{historyError}</p>}
        {!historyError && history.length === 0 && (
          <p className="empty-note">
            هنوز اقدام مهمی با دستیار انجام نشده است؛ ساخت دستگاه/کاربر،
            تخصیص، تبدیل/رد درخواست و ویرایش‌ها اینجا با مقدار قبلی و
            جدید ثبت می‌شوند.
          </p>
        )}
        {history.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>زمان</th>
                  <th>رکورد</th>
                  <th>تغییر</th>
                  <th>قبلی ← جدید</th>
                  <th>انجام‌دهنده</th>
                </tr>
              </thead>
              <tbody>
                {history.map((item) => (
                  <tr key={item.id}>
                    <td>{formatDateTime(item.createdAt)}</td>
                    <td>{item.entityLabel}</td>
                    <td>{item.fieldName ?? item.summary}</td>
                    <td>
                      {item.oldValue ?? '—'} ← {item.newValue ?? '—'}
                    </td>
                    <td>{item.actorName}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
