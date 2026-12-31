import Icon from '@/shared/components/icons.tsx';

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
    title: 'بسته اسناد اعتباربخشی',
    text: 'چک‌لیست آمادگی و شاخص‌های بازرس با خروجی اکسل و PDF و zip اسناد',
  },
  {
    icon: 'users' as const,
    title: 'کاربران و نقش‌ها',
    text: 'دسترسی هر نقش، از مدیر سیستم تا درخواست‌کننده',
  },
  {
    icon: 'chat' as const,
    title: 'اعلام اشکالات',
    text: 'گزارش مشکل در برنامه و دریافت پاسخ مدیر',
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
    </div>
  );
}
