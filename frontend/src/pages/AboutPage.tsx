import Icon from '../components/icons.tsx';

const ABOUT_FEATURES = [
  {
    icon: 'monitor' as const,
    title: 'پرونده کامل تجهیز',
    text: 'مشخصات، وضعیت، تاریخچه و اسناد هر دستگاه در یک صفحه',
  },
  {
    icon: 'calendarCheck' as const,
    title: 'سرویس دوره‌ای',
    text: 'برنامه‌های نگهداشت پیشگیرانه و تقویم سررسیدها',
  },
  {
    icon: 'filePlus' as const,
    title: 'درخواست تعمیر',
    text: 'ثبت خرابی با کاتالوگ ساخت‌یافته علت و شدت',
  },
  {
    icon: 'wrench' as const,
    title: 'دستور کار',
    text: 'پیگیری تعمیر از ثبت تا تحویل و بستن کار',
  },
  {
    icon: 'chart' as const,
    title: 'گزارش اعتباربخشی',
    text: 'گزارش آماده بازرسی، با خروجی اکسل',
  },
  {
    icon: 'users' as const,
    title: 'کاربران و نقش‌ها',
    text: 'دسترسی هر نقش، از مدیر سیستم تا درخواست‌کننده',
  },
];

export default function AboutPage() {
  return (
    <div>
      <h1 className="page-title">درباره نگهدار سلامت</h1>
      <p className="page-subtitle">
        سامانه نگهداری و تعمیرات تجهیزات بیمارستانی
      </p>

      <section className="about-section" aria-label="درباره برنامه">
        <p>
          نگهدار سلامت سامانه نگهداری و تعمیرات تجهیزات بیمارستانی است.
          پرونده کامل هر تجهیز — مشخصات، وضعیت، سرویس‌های دوره‌ای، تعمیرات،
          کالیبراسیون و قراردادها — با یک جست‌وجو در دسترس است؛ تا تجهیزات
          حیاتی بیمارستان همیشه آماده‌به‌کار بمانند.
        </p>
        <div className="about-features">
          {ABOUT_FEATURES.map((f) => (
            <div key={f.title} className="about-feature">
              <Icon name={f.icon} className="about-feature-icon" />
              <strong>{f.title}</strong>
              <span>{f.text}</span>
            </div>
          ))}
        </div>
      </section>

      <footer className="contact-section" aria-label="ارتباط با ما">
        <h2>ارتباط با ما</h2>
        <p>
          برای خرید، پشتیبانی و درخواست نمایش (دمو) با ما در ارتباط باشید.
        </p>
        <ul className="contact-list">
          <li>
            <span>تلفن</span>
            <span className="contact-value">به‌زودی</span>
          </li>
          <li>
            <span>ایمیل</span>
            <span className="contact-value">به‌زودی</span>
          </li>
        </ul>
      </footer>
    </div>
  );
}
