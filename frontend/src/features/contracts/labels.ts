// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export const SERVICE_LEVEL_LABELS: Record<string, string> = {
  BASIC: 'پایه',
  STANDARD: 'استاندارد',
  PREMIUM: 'ویژه',
  FULL: 'کامل',
};

export const CONTRACT_EXPIRY_LABELS: Record<string, string> = {
  ACTIVE: 'فعال',
  EXPIRING: 'رو به انقضا (۹۰ روز آینده)',
  EXPIRED: 'منقضی (معوق)',
  UPCOMING: 'شروع‌نشده',
  TERMINATED: 'فسخ‌شده',
  RENEWED: 'تمدیدشده',
};

// متن پوشش قرارداد: «قطعه، اجرت، دستگاه جایگزین، PM» یا «بدون پوشش».
export function coverageText(contract: {
  coversParts: boolean;
  coversLabor: boolean;
  coversLoaner: boolean;
  coversPm: boolean;
}): string {
  const parts: string[] = [];
  if (contract.coversParts) parts.push('قطعه');
  if (contract.coversLabor) parts.push('اجرت');
  if (contract.coversLoaner) parts.push('دستگاه جایگزین');
  if (contract.coversPm) parts.push('PM');
  return parts.length > 0 ? parts.join('، ') : 'بدون پوشش';
}
