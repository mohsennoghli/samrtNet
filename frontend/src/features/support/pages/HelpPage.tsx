import { useState } from 'react';
import { StatusLegend } from '@/shared/components/StatusBadge.tsx';

// آموزش و راهنمای داخل برنامه (گام ۲۰): مسیر شروع سریع هر نقش،
// گردش‌های اصلی با لینک صفحه مربوط، پرسش‌های پرتکرار و عیب‌یابی
// نصب/ورود/ایمیل/پیامک. برای همه کاربران باز است.

const ROLES = [
  'مدیر سیستم',
  'سرپرست نت',
  'تکنسین',
  'درخواست‌کننده',
  'مدیر بیمارستان',
] as const;

type RoleName = (typeof ROLES)[number];

interface Step {
  text: string;
  route?: string;
  routeLabel?: string;
}

const QUICK_START: Record<RoleName, Step[]> = {
  'مدیر سیستم': [
    { text: 'رمز پیش‌فرض مدیر را عوض کنید و یک مدیر سیستم دوم بسازید.', route: 'users', routeLabel: 'کاربران' },
    { text: 'چک‌لیست راه‌اندازی پایلوت را از اول تا آخر کامل کنید.', route: 'pilot', routeLabel: 'آماده‌سازی پایلوت' },
    { text: 'کاربران هر نقش را با موبایل و ایمیل درست تعریف کنید؛ رمز اولیه موقت است و در اولین ورود عوض می‌شود.', route: 'users', routeLabel: 'کاربران' },
    { text: 'تنظیمات ایمیل و یادآوری را وارد کنید، تست بگیرید و حالت تست را خاموش کنید.', route: 'reminders', routeLabel: 'یادآوری سررسید' },
    { text: 'اولین پشتیبان را بگیرید، دانلود کنید و بیرون سرور نگه دارید.', route: 'pilot', routeLabel: 'پشتیبان‌گیری' },
  ],
  'سرپرست نت': [
    { text: 'دستگاه‌ها را با ایمپورت اکسل یا ثبت دستی وارد کنید و برای هر دستگاه مسئول بگذارید.', route: 'list', routeLabel: 'تجهیزات' },
    { text: 'درخواست‌های تعمیر رسیده را بررسی، به دستور کار تبدیل و به تکنسین تخصیص دهید.', route: 'repair', routeLabel: 'درخواست تعمیر' },
    { text: 'برنامه سرویس دوره‌ای و چک‌لیست PM دستگاه‌های مهم را تنظیم کنید.', route: 'pm', routeLabel: 'سرویس دوره‌ای' },
    { text: 'کلاس خطر و AEM، فراخوان‌ها و قراردادهای سرویس را زیر نظر بگیرید.', route: 'risk', routeLabel: 'کلاس خطر و AEM' },
    { text: 'هر هفته داشبورد و پیش‌بینی خرابی را ببینید تا دستگاه پرخطر غافلگیرتان نکند.', route: 'prediction', routeLabel: 'پیش‌بینی خرابی' },
  ],
  تکنسین: [
    { text: 'کارهای تخصیص‌یافته به خودتان را در «کارهای من» ببینید؛ روی موبایل هم کار می‌کند.', route: 'myworkorders', routeLabel: 'کارهای من' },
    { text: 'هنگام شروع کار وضعیت دستور کار را عوض کنید و قطعه مصرفی را از انبار ثبت کنید.', route: 'workorders', routeLabel: 'دستور کار' },
    { text: 'چک‌لیست PM را مرحله‌به‌مرحله انجام دهید و برای هر مرحله نتیجه و عکس بگذارید.', route: 'pmchecklist', routeLabel: 'چک‌لیست PM تصویری' },
    { text: 'با اسکن QR روی برچسب دستگاه، پرونده‌اش را همان‌جا باز کنید.', route: 'scan', routeLabel: 'اسکن QR دستگاه' },
    { text: 'بعد از اتمام، علت و حالت خرابی را از کاتالوگ انتخاب کنید تا گزارش‌ها درست شوند.', route: 'catalog', routeLabel: 'کاتالوگ خرابی' },
  ],
  'درخواست‌کننده': [
    { text: 'خرابی دستگاه بخش‌تان را با جست‌وجوی نام یا کد دستگاه ثبت کنید؛ اگر دستگاه را نمی‌شناسید، QR برچسبش را اسکن کنید.', route: 'repair', routeLabel: 'درخواست تعمیر' },
    { text: 'وضعیت درخواست‌تان را همان صفحه دنبال کنید؛ وقتی دستور کار شد شماره‌اش را می‌بینید.', route: 'repair', routeLabel: 'درخواست‌های من' },
    { text: 'بعد از تعمیر، تحویل دستگاه را تأیید کنید تا کار بسته شود؛ اگر درست نشده بود رد کنید و دلیل بنویسید.', route: 'workorders', routeLabel: 'دستور کار' },
  ],
  'مدیر بیمارستان': [
    { text: 'داشبورد مدیر در صفحه خانه: دستگاه خراب، دستور کار معوق، PM به‌موقع و هزینه هر بخش در یک نگاه.', route: 'home', routeLabel: 'خانه' },
    { text: 'بسته اسناد اعتباربخشی را با چک‌لیست آمادگی و خروجی اکسل/PDF برای بازرس آماده کنید.', route: 'reports', routeLabel: 'بسته اسناد اعتباربخشی' },
    { text: 'پیش‌بینی خرابی نشان می‌دهد کدام دستگاه‌ها زودتر خراب می‌شوند تا پیش از حادثه تصمیم بگیرید.', route: 'prediction', routeLabel: 'پیش‌بینی خرابی' },
    { text: 'برای دستگاه‌های پرهزینه، پیشنهاد تعمیر یا تعویض و تصمیم‌تان را ثبت کنید.', route: 'lifecycle', routeLabel: 'تعمیر یا تعویض' },
  ],
};

const WORKFLOWS: { title: string; steps: Step[] }[] = [
  {
    title: 'خرابی دستگاه: از درخواست تا تأیید تحویل',
    steps: [
      { text: 'بخش درخواست تعمیر ثبت می‌کند.', route: 'repair', routeLabel: 'درخواست تعمیر' },
      { text: 'سرپرست نت درخواست را بررسی و به دستور کار تبدیل و تخصیص می‌دهد.', route: 'repair', routeLabel: 'بررسی درخواست‌ها' },
      { text: 'تکنسین کار را انجام می‌دهد، قطعه مصرفی و علت خرابی را ثبت می‌کند.', route: 'myworkorders', routeLabel: 'کارهای من' },
      { text: 'بخش تحویل را تأیید می‌کند و دستور کار بسته می‌شود.', route: 'workorders', routeLabel: 'دستور کار' },
    ],
  },
  {
    title: 'سرویس دوره‌ای (PM) و کالیبراسیون',
    steps: [
      { text: 'برنامه PM هر دستگاه با دوره و مسئول ساخته می‌شود.', route: 'pm', routeLabel: 'سرویس دوره‌ای' },
      { text: 'سررسیدها در تقویم نت دیده و با ایمیل/پیامک یادآوری می‌شوند.', route: 'calendar', routeLabel: 'تقویم نت' },
      { text: 'اجرای PM با چک‌لیست تصویری و ثبت نتیجه هر مرحله انجام می‌شود.', route: 'pmchecklist', routeLabel: 'چک‌لیست PM' },
      { text: 'سابقه PM و کالیبراسیون در پرونده دستگاه می‌ماند.', route: 'list', routeLabel: 'تجهیزات' },
    ],
  },
  {
    title: 'دستگاه پیدا نشد، جایگزین و اسقاط',
    steps: [
      { text: 'پیدا نشدن دستگاه ثبت و جست‌وجو دنبال می‌شود.', route: 'missing', routeLabel: 'دستگاه پیدا نشد و UTL' },
      { text: 'تا برگشت دستگاه، دستگاه جایگزین به بخش داده می‌شود.', route: 'loaners', routeLabel: 'دستگاه جایگزین' },
      { text: 'اگر تعمیر نمی‌ارزد، تصمیم تعمیر یا تعویض و اسقاط با دلیل ثبت می‌شود.', route: 'lifecycle', routeLabel: 'تعمیر یا تعویض' },
    ],
  },
  {
    title: 'گزارش و اعتباربخشی',
    steps: [
      { text: 'داشبورد مدیر شاخص‌ها را با تعریف شفاف کنار هر عدد نشان می‌دهد.', route: 'home', routeLabel: 'خانه' },
      { text: 'بسته اسناد اعتباربخشی چک‌لیست آمادگی و اسناد را یکجا خروجی می‌دهد.', route: 'reports', routeLabel: 'بسته اسناد' },
      { text: 'پیش‌بینی خرابی دستگاه‌های پرخطر و هم‌مدل‌هایشان را هشدار می‌دهد.', route: 'prediction', routeLabel: 'پیش‌بینی خرابی' },
    ],
  },
];

const FAQ: { q: string; a: string }[] = [
  {
    q: 'رمز اولم را مدیر داده است؛ چرا برنامه اول از من تغییر رمز می‌خواهد؟',
    a: 'رمز اولیه موقت است تا فقط خودتان رمزتان را بدانید. رمز تازه حداقل ۶ کاراکتر باشد؛ بعد از تغییر، با رمز تازه دوباره وارد شوید.',
  },
  {
    q: 'رمز را فراموش کرده‌ام؛ چه کار کنم؟',
    a: 'از مدیر سیستم بخواهید رمزتان را از صفحه «کاربران» بازنشانی کند. رمز بازنشانی‌شده هم موقت است و در اولین ورود عوض می‌شود.',
  },
  {
    q: 'چرا بعضی صفحه‌ها یا دکمه‌ها را نمی‌بینم؟',
    a: 'دسترسی بر اساس نقش است. اگر کاری به نقش‌تان مربوط است ولی دسترسی ندارید، از مدیر سیستم بخواهید نقشتان را در «آماده‌سازی پایلوت ← نقش‌ها و مجوزها» بررسی کند.',
  },
  {
    q: 'دستگاه بخش ما در فهرست نیست؛ درخواست تعمیر چطور ثبت کنم؟',
    a: 'اول با کد یا بخشی از نام جست‌وجو کنید و QR برچسب را اسکن کنید. اگر واقعاً نیست، به سرپرست نت بگویید دستگاه را ثبت کند؛ درخواست بدون دستگاه در گزارش‌ها گم می‌شود.',
  },
  {
    q: 'ایمیل یا پیامک یادآوری نمی‌رسد؛ از کجا بفهمم مشکل کجاست؟',
    a: 'در صفحه «یادآوری سررسید» لاگ ارسال را ببینید: اگر «حالت تست» نوشته شده، ارسال واقعی خاموش است؛ اگر «پیکربندی نشده» است، تنظیمات ایمیل/پیامک کامل نیست؛ اگر خطای سرور است، مشخصات SMTP یا پنل پیامک را با مدیر سیستم بررسی کنید.',
  },
  {
    q: 'دستیار چتی چه کارهایی می‌تواند بکند؟',
    a: 'با جمله فارسی می‌توانید دستگاه و دستور کار پیدا کنید و کارهای روزمره مثل ساخت دستگاه/کاربر و تخصیص را با پیش‌نمایش و تأیید خودتان انجام دهید. هر تغییر مهم پیش از اجرا نشان داده می‌شود.',
  },
  {
    q: 'داده‌ها کجا نگه داشته می‌شوند و پشتیبان چطور گرفته می‌شود؟',
    a: 'روی سرور خود بیمارستان. پشتیبان روزانه خودکار گرفته می‌شود و مدیر سیستم از «آماده‌سازی پایلوت ← پشتیبان‌گیری» می‌تواند همان لحظه پشتیبان بگیرد و دانلود کند.',
  },
];

const TROUBLESHOOTING: { title: string; items: string[] }[] = [
  {
    title: 'نصب و بالا نیامدن سامانه',
    items: [
      'روی سرور بیمارستان اسکریپت نصب را دوباره اجرا کنید؛ سلامت سرویس‌ها را بررسی و نشانی ورود را نشان می‌دهد.',
      'اگر صفحه باز نمی‌شود، اول مطمئن شوید Docker روی سرور روشن است و پورت ۸۰ آزاد است.',
      'اگر فرانت‌اند باز می‌شود ولی ورود خطای شبکه می‌دهد، بک‌اند هنوز بالا نیامده است؛ یک دقیقه صبر و صفحه را تازه کنید.',
      'راهنمای کامل نصب در فایل docs/PILOT-INSTALL.fa.md کنار برنامه است.',
    ],
  },
  {
    title: 'ورود و رمز عبور',
    items: [
      'نام کاربری را دقیق و با حروف کوچک انگلیسی وارد کنید؛ رمز به بزرگی/کوچکی حروف حساس است.',
      'چند ورود ناموفق پشت سر هم حساب را موقت قفل می‌کند؛ کمی صبر کنید یا از مدیر سیستم بازنشانی رمز بخواهید.',
      'اگر بعد از بازیابی پشتیبان وارد نمی‌شوید، رمزتان به وضعیت زمان پشتیبان برگشته است؛ با رمز همان زمان وارد شوید یا از مدیر بازنشانی بگیرید.',
    ],
  },
  {
    title: 'ایمیل یادآوری',
    items: [
      'در «یادآوری سررسید» مشخصات SMTP بیمارستان و نشانی فرستنده را وارد و ارسال آزمایشی بگیرید.',
      'ایمیل کاربران باید در صفحه «کاربران» ثبت شده باشد؛ کاربر بدون ایمیل، ایمیل نمی‌گیرد.',
      'اگر لاگ «حالت تست» است، بعد از تست موفق حالت تست را خاموش کنید.',
    ],
  },
  {
    title: 'پیامک یادآوری',
    items: [
      'کلید API و شماره فرستنده کاوه‌نگار فقط در فایل .env سرور بیمارستان گذاشته می‌شود، نه داخل برنامه.',
      'شماره موبایل کاربران باید درست و فعال باشد؛ موجودی پنل پیامک را هم بررسی کنید.',
      'بعد از تغییر .env، سرویس‌ها باید با اسکریپت نصب دوباره بالا بیایند.',
    ],
  },
];

export default function HelpPage({
  currentRole,
  onNavigate,
}: {
  currentRole?: string | null;
  onNavigate: (name: string) => void;
}) {
  const initial: RoleName = (ROLES as readonly string[]).includes(
    currentRole ?? '',
  )
    ? (currentRole as RoleName)
    : 'سرپرست نت';
  const [role, setRole] = useState<RoleName>(initial);
  const [openFaq, setOpenFaq] = useState<number | null>(0);

  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">آموزش و راهنما</h1>
          <p className="page-subtitle">
            شروع سریع هر نقش، گردش‌های اصلی، پرسش‌های پرتکرار و عیب‌یابی
          </p>
        </div>
      </div>

      <section className="help-section">
        <h2 className="pilot-group-title">رنگ و نشان وضعیت‌ها</h2>
        <p className="form-note">
          در همه صفحه‌ها رنگ هر وضعیت یک معنا دارد و کنار متن، آیکون همان
          وضعیت هم هست؛ پس لازم نیست رنگ‌ها را حفظ کنید:
        </p>
        <StatusLegend />
      </section>

      <section className="help-section">
        <h2 className="pilot-group-title">شروع سریع بر اساس نقش</h2>
        <div className="chip-row" role="tablist">
          {ROLES.map((name) => (
            <button
              key={name}
              type="button"
              className={`chip${role === name ? ' chip-active' : ''}`}
              onClick={() => setRole(name)}
            >
              {name}
              {name === currentRole ? ' (نقش شما)' : ''}
            </button>
          ))}
        </div>
        <ol className="help-steps">
          {QUICK_START[role].map((step, index) => (
            <li key={index} className="help-step">
              <span>{step.text}</span>
              {step.route && (
                <button
                  type="button"
                  className="btn btn-small"
                  onClick={() => onNavigate(step.route as string)}
                >
                  {step.routeLabel}
                </button>
              )}
            </li>
          ))}
        </ol>
      </section>

      <section className="help-section">
        <h2 className="pilot-group-title">گردش‌های اصلی سامانه</h2>
        {WORKFLOWS.map((workflow) => (
          <div key={workflow.title} className="help-workflow">
            <h3>{workflow.title}</h3>
            <ol className="help-steps">
              {workflow.steps.map((step, index) => (
                <li key={index} className="help-step">
                  <span>{step.text}</span>
                  {step.route && (
                    <button
                      type="button"
                      className="btn btn-small"
                      onClick={() => onNavigate(step.route as string)}
                    >
                      {step.routeLabel}
                    </button>
                  )}
                </li>
              ))}
            </ol>
          </div>
        ))}
      </section>

      <section className="help-section">
        <h2 className="pilot-group-title">پرسش‌های پرتکرار</h2>
        {FAQ.map((item, index) => (
          <div key={index} className="help-faq">
            <button
              type="button"
              className="help-faq-q"
              aria-expanded={openFaq === index}
              onClick={() => setOpenFaq(openFaq === index ? null : index)}
            >
              {item.q}
            </button>
            {openFaq === index && <p className="help-faq-a">{item.a}</p>}
          </div>
        ))}
      </section>

      <section className="help-section">
        <h2 className="pilot-group-title">عیب‌یابی</h2>
        {TROUBLESHOOTING.map((section) => (
          <div key={section.title} className="help-workflow">
            <h3>{section.title}</h3>
            <ul className="help-bullets">
              {section.items.map((item, index) => (
                <li key={index}>{item}</li>
              ))}
            </ul>
          </div>
        ))}
        <p className="form-note">
          اشکال برنامه را از صفحه «اعلام اشکالات» ثبت کنید تا در سابقه بماند.
        </p>
        <button
          type="button"
          className="btn"
          onClick={() => onNavigate('bugreports')}
        >
          اعلام اشکالات
        </button>
      </section>
    </div>
  );
}
