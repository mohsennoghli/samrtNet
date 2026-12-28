// صفحه اختصاصی «دستیار چتی» — همان کارهای برنامه با جمله فارسی.
// رابط قبلی (منو و صفحه‌ها) سر جایش است؛ این صفحه فقط یک راه متنی اضافه است.
import AssistantConversation, {
  type AssistantNavigation,
} from '../components/AssistantConversation.tsx';
import Icon from '../components/icons.tsx';

export default function AssistantPage({
  navigation,
}: {
  navigation: AssistantNavigation;
}) {
  return (
    <div className="assistant-page">
      <header className="assistant-page-head">
        <div className="assistant-avatar assistant-page-avatar">
          <Icon name="chat" />
        </div>
        <div>
          <h1 className="page-title">دستیار چتی</h1>
          <p className="page-subtitle">
            با تایپ یا دکمه میکروفون، یک جمله فارسی بگو چه کاری انجام شود؛
            مثلاً «برای این وسیله حکم کار بزن». متن صدا قبل از اجرا در کادر
            نوشته می‌شود تا بررسی و در صورت نیاز اصلاحش کنی. نتیجه هر کار
            همین‌جا نشان داده می‌شود و دکمه مشاهده رکورد دارد.
          </p>
        </div>
      </header>

      <section className="assistant-page-card" aria-label="گفت‌وگو با دستیار چتی">
        <AssistantConversation navigation={navigation} />
      </section>

      <p className="assistant-page-note">
        فرمان صوتی دو حالت دارد: «آفلاین محلی» صدا را روی همین سرور و
        بدون اینترنت به متن تبدیل می‌کند و «مرورگر» از تشخیص صدای مرورگر
        استفاده می‌کند که در Chrome و Edge بهتر است و معمولاً اینترنت
        می‌خواهد. هر دو به اجازه میکروفون نیاز دارند. اگر چند دستگاه شبیه نام گفته‌شده باشد،
        دستیار اجرا نمی‌کند و اول می‌پرسد کدام‌یکی. حذف از چت انجام نمی‌شود.
      </p>
    </div>
  );
}
