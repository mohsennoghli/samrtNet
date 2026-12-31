// سرویس‌ورکر سبک نگهدار سلامت (گام ۵): فقط پوسته برنامه (HTML/JS/CSS و
// آیکن‌ها) کش می‌شود تا برنامه بدون اتصال هم باز شود و تکنسین به صف
// آفلاین دستور کارها برسد. درخواست‌های API هرگز کش نمی‌شوند؛ داده
// آفلاین در IndexedDB است (src/offline.ts).
const CACHE = 'negahdar-shell-v1';
const SHELL = ['/', '/index.html', '/manifest.webmanifest', '/favicon.svg', '/icon-192.png', '/icon-512.png'];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE).then((cache) => cache.addAll(SHELL)).then(() => self.skipWaiting()),
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);
  // فقط GET هم‌مبدأ؛ API و سرویس تحلیل همیشه از شبکه.
  if (event.request.method !== 'GET' || url.origin !== self.location.origin) return;
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/ai/')) return;

  if (event.request.mode === 'navigate') {
    // ناوبری: اول شبکه، آفلاین پوسته کش‌شده.
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          const copy = response.clone();
          caches.open(CACHE).then((cache) => cache.put('/index.html', copy));
          return response;
        })
        .catch(() => caches.match('/index.html')),
    );
    return;
  }

  // فایل‌های ثابت ساخته‌شده (assets با هش در نام): کش اول، بعد شبکه و ذخیره.
  event.respondWith(
    caches.match(event.request).then(
      (cached) =>
        cached ||
        fetch(event.request).then((response) => {
          if (response.ok) {
            const copy = response.clone();
            caches.open(CACHE).then((cache) => cache.put(event.request, copy));
          }
          return response;
        }),
    ),
  );
});
