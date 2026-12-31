// QR و بارکد دستگاه (گام ۳ نقشه ۲۰ گام):
// داخل QR لینک پرونده دستگاه است تا اسکن با دوربین موبایل (حتی بیرون برنامه)
// برنامه را روی همان دستگاه باز کند؛ اسکنر داخلی و ورود دستی هم کد را می‌فهمند.

/** لینکی که داخل QR برچسب نوشته می‌شود: آدرس فعلی برنامه + کد دستگاه */
export function equipmentQrPayload(code: string): string {
  const base = `${window.location.origin}${window.location.pathname}`;
  return `${base}?equipment=${encodeURIComponent(code)}`;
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
