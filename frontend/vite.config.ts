import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// فرانت‌اند در حالت توسعه (npm run dev) درخواست‌های /api را به بک‌اند لوکال می‌فرستد.
// در حالت داکر، nginx همین کار را می‌کند (نگاه کنید به nginx.conf).
export default defineConfig({
  plugins: [react()],
  resolve: {
    // alias مسیر: @/ یعنی src/ (هم‌خوان با paths در tsconfig.json)
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    // روی شبکه محلی هم گوش بدهد تا گوشی با آی‌پی کامپیوتر برنامه را باز کند.
    host: true,
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      // نکته: Vite برخلاف nginx پیشوند مسیر را خودش حذف نمی‌کند؛ اگر rewrite
      // نباشد درخواست «/ai/stats/mtbf» همان‌طور به «localhost:8000/ai/stats/mtbf»
      // می‌رسد و سرویس پایتون (که روت‌هایش از ریشه است) 404 می‌دهد و صفحه
      // پیش‌بینی به اشتباه «سرویس پایین است» نشان می‌دهد. nginx این کار را با
      // اسلش انتهایی proxy_pass انجام می‌دهد.
      '/ai': {
        target: 'http://localhost:8000',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/ai/, ''),
      },
    },
  },
});
