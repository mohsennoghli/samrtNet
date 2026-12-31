#!/usr/bin/env bash
# نصب یک‌کلیکی نگهدار سلامت روی سرور بیمارستان (لینوکس/مک) — گام ۲۰
# پیش‌نیاز Docker را بررسی می‌کند، اگر .env نباشد از نمونه می‌سازد و
# رمز دیتابیس و راز JWT را تصادفی می‌گذارد (بدون چاپ در خروجی)،
# سرویس‌ها را بالا می‌آورد و سلامت بک‌اند را بررسی می‌کند.
# حالت بررسی بدون نصب:  ./scripts/install.sh --dry-run
set -euo pipefail

cd "$(dirname "$0")/.."
DRY_RUN=0
if [ "${1:-}" = "--dry-run" ]; then
  DRY_RUN=1
fi

echo "== نگهدار سلامت: نصب پایلوت بیمارستان =="

if ! command -v docker >/dev/null 2>&1; then
  echo "خطا: Docker روی این سرور نیست. اول Docker را نصب کنید: https://docs.docker.com/get-docker/"
  exit 1
fi
if ! docker compose version >/dev/null 2>&1; then
  echo "خطا: Docker Compose (نسخه ۲) پیدا نشد. Docker را به‌روز کنید."
  exit 1
fi
echo "Docker و Docker Compose آماده است."

random_secret() {
  # ۳۲ بایت تصادفی به‌صورت hex؛ مقدار هرگز چاپ نمی‌شود.
  if command -v openssl >/dev/null 2>&1; then
    openssl rand -hex 32
  else
    head -c 32 /dev/urandom | od -An -tx1 | tr -d ' \n'
  fi
}

if [ -f .env ]; then
  echo "فایل .env از قبل هست؛ همان استفاده می‌شود (رمزها دست نمی‌خورند)."
elif [ "$DRY_RUN" = "1" ]; then
  echo "[بررسی خشک] .env ساخته می‌شد: رمز دیتابیس و JWT_SECRET تصادفی و امن، بدون چاپ در خروجی."
else
  cp .env.example .env
  DB_PASSWORD="$(random_secret)"
  JWT_SECRET_VALUE="$(random_secret)"
  # جایگزینی بدون چاپ مقدارها؛ فایل موقت با دسترسی محدود.
  umask 077
  sed -i.bak \
    -e "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=${DB_PASSWORD}|" \
    -e "s|^JWT_SECRET=.*|JWT_SECRET=${JWT_SECRET_VALUE}|" \
    .env
  rm -f .env.bak
  chmod 600 .env
  unset DB_PASSWORD JWT_SECRET_VALUE
  echo "فایل .env با رمزهای تصادفی امن ساخته شد (رمزها در خروجی چاپ نشدند)."
  echo "از فایل .env یک نسخه امن بیرون سرور نگه دارید؛ بدون آن بازیابی دیتابیس ممکن نیست."
fi

if [ "$DRY_RUN" = "1" ]; then
  echo "[بررسی خشک] دستور اجرا می‌شد: docker compose up -d --build"
  echo "[بررسی خشک] بعد سلامت http://localhost:8080/api/health بررسی و نشانی ورود چاپ می‌شد."
  exit 0
fi

echo "در حال ساخت و بالا آوردن سرویس‌ها (بار اول چند دقیقه طول می‌کشد)…"
docker compose up -d --build

echo "در انتظار آماده شدن بک‌اند…"
for i in $(seq 1 60); do
  if command -v curl >/dev/null 2>&1; then
    if curl -fsS http://localhost:8080/api/health 2>/dev/null | grep -q '"UP"'; then
      break
    fi
  elif wget -qO- http://localhost:8080/api/health 2>/dev/null | grep -q '"UP"'; then
    break
  fi
  if [ "$i" = "60" ]; then
    echo "هشدار: بک‌اند در ۵ دقیقه آماده نشد. لاگ را ببینید: docker compose logs backend"
    exit 1
  fi
  sleep 5
done

echo ""
echo "نگهدار سلامت بالا آمد."
echo "نشانی ورود روی همین سرور: http://localhost"
echo "از رایانه‌های شبکه بیمارستان با آی‌پی ثابت سرور وارد شوید: http://<آی‌پی-سرور>"
echo "ورود اول: کاربر admin با رمز 123456 — بلافاصله رمز را عوض کنید و مدیر دوم بسازید."
echo "بعد از ورود، چک‌لیست «آماده‌سازی پایلوت» را از منوی مدیریت کامل کنید."
