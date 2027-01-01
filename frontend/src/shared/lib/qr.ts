// QR و بارکد دستگاه (گام ۳ نقشه ۲۰ گام):
// داخل QR لینک پرونده دستگاه است تا اسکن با دوربین موبایل (حتی بیرون برنامه)
// برنامه را روی همان دستگاه باز کند؛ اسکنر داخلی و ورود دستی هم کد را می‌فهمند.
//
// آدرس داخل QR هرگز نباید localhost ثابت باشد: گوشی هنگام اسکن، localhost را
// روی خودش باز می‌کند و به برنامه نمی‌رسد. آدرس از این ترتیب می‌آید:
// ۱) «آدرس عمومی برنامه» که مدیر در تنظیمات تعیین کرده (آی‌پی شبکه یا دامنه بیمارستان)
// ۲) آدرس فعلی مرورگر کاربر هنگام ساخت برچسب (اگر برنامه با آی‌پی شبکه باز شده، همان)

import { useEffect, useState } from 'react';
import { request } from '@/shared/api/client.ts';
import {
  currentAppBaseUrl,
  resolveQrBaseUrl,
} from '@/shared/lib/qr-address.ts';

export {
  currentAppBaseUrl,
  equipmentQrPayload,
  isLocalOnlyUrl,
  resolveQrBaseUrl,
} from '@/shared/lib/qr-address.ts';

// آدرس عمومی تنظیم‌شده یک بار خوانده و در حافظه نگه داشته می‌شود تا همه
// QRهای صفحه از همان آدرس استفاده کنند؛ بعد از ذخیره تنظیمات، رویداد زیر
// آن را تازه می‌کند.
let cachedPublicBaseUrl: string | null = null;
let publicBaseUrlPromise: Promise<string> | null = null;
const PUBLIC_BASE_URL_EVENT = 'negahdar-public-base-url-changed';

export function setCachedPublicBaseUrl(value: string): void {
  cachedPublicBaseUrl = value.trim().replace(/\/+$/, '');
  window.dispatchEvent(new CustomEvent(PUBLIC_BASE_URL_EVENT));
}

function loadPublicBaseUrl(): Promise<string> {
  if (cachedPublicBaseUrl !== null) return Promise.resolve(cachedPublicBaseUrl);
  if (!publicBaseUrlPromise) {
    publicBaseUrlPromise = request<{ publicBaseUrl: string }>('/api/app-settings')
      .then((settings) => {
        cachedPublicBaseUrl = (settings.publicBaseUrl ?? '').trim().replace(/\/+$/, '');
        return cachedPublicBaseUrl;
      })
      .catch(() => {
        // اگر تنظیمات خوانده نشد، آدرس فعلی مرورگر به کار می‌رود.
        cachedPublicBaseUrl = '';
        return cachedPublicBaseUrl;
      });
  }
  return publicBaseUrlPromise;
}

/** آدرس پایه‌ای که QRها باید با آن ساخته شوند (تنظیم‌شده یا آدرس فعلی) */
export function useQrBaseUrl(): string {
  const [baseUrl, setBaseUrl] = useState<string>(() =>
    resolveQrBaseUrl(cachedPublicBaseUrl, currentAppBaseUrl()),
  );

  useEffect(() => {
    let alive = true;
    const refresh = () => {
      if (alive) {
        setBaseUrl(resolveQrBaseUrl(cachedPublicBaseUrl, currentAppBaseUrl()));
      }
    };
    void loadPublicBaseUrl().then(refresh);
    window.addEventListener(PUBLIC_BASE_URL_EVENT, refresh);
    return () => {
      alive = false;
      window.removeEventListener(PUBLIC_BASE_URL_EVENT, refresh);
    };
  }, []);

  return baseUrl;
}

/** نرمال‌سازی کد ورودی دستی/اسکن: ارقام فارسی و عربی به لاتین، حذف فاصله اضافه */
export function normalizeCodeInput(value: string): string {
  return value
    .trim()
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
    .replace(/[٠-٩]/g, (d) => String('٠١٢٣٤٥٦٧٨٩'.indexOf(d)))
    .replace(/\s+/g, '');
}

/**
 * کد دستگاه را از متن اسکن‌شده درمی‌آورد. شکل‌های پشتیبانی‌شده:
 * - لینک برچسب: https://…/?equipment=MON-0001
 * - لینک هش: https://…/#/equipment/MON-0001
 * - خود کد به‌تنهایی (بارکد یا برچسب قدیمی): MON-0001
 * اگر متن هیچ‌کدام نباشد null برمی‌گردد.
 */
export function extractEquipmentCode(scanned: string): string | null {
  const text = scanned.trim();
  if (!text) return null;

  try {
    const url = new URL(text);
    const fromQuery = url.searchParams.get('equipment');
    if (fromQuery) return normalizeCodeInput(fromQuery) || null;
    const hashMatch = url.hash.match(/equipment\/([^/?#]+)/);
    if (hashMatch) return normalizeCodeInput(decodeURIComponent(hashMatch[1])) || null;
    // لینک دیگری است و کد دستگاه ندارد.
    return null;
  } catch {
    // لینک نیست؛ خود متن را کد دستگاه حساب می‌کنیم (بارکد/برچسب قدیمی).
    const code = normalizeCodeInput(text);
    return code || null;
  }
}
