#!/usr/bin/env bash
# پشتیبان‌گیری سمت سرور بیمارستان (لینوکس) — گام ۲۰
# راه اصلی پشتیبان‌گیری داخل برنامه است (آماده‌سازی پایلوت ←
# پشتیبان‌گیری، روزانه خودکار). این اسکریپت برای وقتی است که
# برنامه بالا نمی‌آید: مستقیم از کانتینر PostgreSQL خروجی می‌گیرد
# و پیوست‌ها را از کانتینر بک‌اند برمی‌دارد. رمز چاپ نمی‌شود.
# استفاده: ./scripts/backup.sh [پوشه مقصد]   (پیش‌فرض: ./backups-host)
set -euo pipefail

cd "$(dirname "$0")/.."
DEST="${1:-./backups-host}"
STAMP="$(date +%Y%m%d-%H%M%S)"
TARGET="${DEST}/backup-host-${STAMP}"
mkdir -p "${TARGET}"

if [ ! -f .env ]; then
  echo "خطا: فایل .env نیست؛ اول اسکریپت نصب را اجرا کنید."
  exit 1
fi
# فقط نام دیتابیس و کاربر خوانده می‌شود؛ رمز داخل کانتینر می‌ماند.
POSTGRES_DB="$(grep -E '^POSTGRES_DB=' .env | cut -d= -f2- || true)"
POSTGRES_USER="$(grep -E '^POSTGRES_USER=' .env | cut -d= -f2- || true)"
POSTGRES_DB="${POSTGRES_DB:-negahdar}"
POSTGRES_USER="${POSTGRES_USER:-negahdar}"

echo "خروجی دیتابیس PostgreSQL…"
docker compose exec -T postgres \
  pg_dump -U "${POSTGRES_USER}" -d "${POSTGRES_DB}" -Fc \
  > "${TARGET}/database.dump"

echo "فایل‌های پیوست…"
docker compose exec -T backend \
  tar -czf - -C /app/data attachments \
  > "${TARGET}/attachments.tar.gz" || \
  echo "هشدار: پیوست‌ها برداشته نشد (شاید هنوز پیوستی نیست)."

cat > "${TARGET}/manifest.txt" <<EOF
app=negahdar-salamat
kind=HOST_SCRIPT
created_at=${STAMP}
database=${POSTGRES_DB}
EOF

echo "پشتیبان ساخته شد: ${TARGET}"
echo "یک نسخه را بیرون سرور بیمارستان نگه دارید."
echo "بازیابی این پشتیبان: راهنمای docs/PILOT-INSTALL.fa.md بخش بازیابی."
