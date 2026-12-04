import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// فرانت‌اند در حالت توسعه (npm run dev) درخواست‌های /api را به بک‌اند لوکال می‌فرستد.
// در حالت داکر، nginx همین کار را می‌کند (نگاه کنید به nginx.conf).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/ai': 'http://localhost:8000',
    },
  },
});
