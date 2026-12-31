import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import '@/shared/styles/index.css';
import App from '@/app/App.tsx';

// PWA سبک (گام ۵): پوسته برنامه کش می‌شود تا آفلاین هم باز شود.
// فقط در بیلد نهایی؛ در توسعه (npm run dev) سرویس‌ورکر ثبت نمی‌شود.
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {
      // ثبت نشدن سرویس‌ورکر نباید برنامه را از کار بیندازد.
    });
  });
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
