export default function ContactPage() {
  return (
    <div>
      <h1 className="page-title">ارتباط با ما</h1>
      <p className="page-subtitle">
        برای خرید، پشتیبانی و درخواست نمایش (دمو) با ما در ارتباط باشید
      </p>

      <section className="contact-section" aria-label="ارتباط با ما">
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
      </section>
    </div>
  );
}
