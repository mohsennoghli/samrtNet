# پشتیبان‌گیری سمت سرور بیمارستان (ویندوز) — گام ۲۰
# راه اصلی پشتیبان‌گیری داخل برنامه است (آماده‌سازی پایلوت ←
# پشتیبان‌گیری، روزانه خودکار). این اسکریپت برای وقتی است که
# برنامه بالا نمی‌آید: مستقیم از کانتینر PostgreSQL خروجی می‌گیرد
# و پیوست‌ها را از کانتینر بک‌اند برمی‌دارد. رمز چاپ نمی‌شود.
# استفاده: .\scripts\backup.ps1 [-Dest .\backups-host]
param([string]$Dest = '.\backups-host')

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not (Test-Path '.env')) {
    Write-Host 'خطا: فایل .env نیست؛ اول اسکریپت نصب را اجرا کنید.'
    exit 1
}
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$target = Join-Path $Dest "backup-host-$stamp"
New-Item -ItemType Directory -Force -Path $target | Out-Null

# فقط نام دیتابیس و کاربر خوانده می‌شود؛ رمز داخل کانتینر می‌ماند.
$dbLine = Select-String -Path '.env' -Pattern '^POSTGRES_DB=(.*)$' | Select-Object -First 1
$userLine = Select-String -Path '.env' -Pattern '^POSTGRES_USER=(.*)$' | Select-Object -First 1
$db = if ($dbLine) { $dbLine.Matches[0].Groups[1].Value } else { 'negahdar' }
$user = if ($userLine) { $userLine.Matches[0].Groups[1].Value } else { 'negahdar' }

Write-Host 'خروجی دیتابیس PostgreSQL…'
# خروجی باینری pg_dump باید بدون دست‌کاری PowerShell در فایل بنشیند.
$dumpPath = Join-Path $target 'database.dump'
cmd /c "docker compose exec -T postgres pg_dump -U $user -d $db -Fc > `"$dumpPath`""
if ($LASTEXITCODE -ne 0) {
    Write-Host 'خطا: خروجی دیتابیس گرفته نشد؛ مطمئن شوید سرویس‌ها بالا هستند: docker compose ps'
    exit 1
}

Write-Host 'فایل‌های پیوست…'
$tarPath = Join-Path $target 'attachments.tar.gz'
cmd /c "docker compose exec -T backend tar -czf - -C /app/data attachments > `"$tarPath`""
if ($LASTEXITCODE -ne 0) {
    Write-Host 'هشدار: پیوست‌ها برداشته نشد (شاید هنوز پیوستی نیست).'
}

@"
app=negahdar-salamat
kind=HOST_SCRIPT
created_at=$stamp
database=$db
"@ | Set-Content -Path (Join-Path $target 'manifest.txt') -Encoding utf8

Write-Host "پشتیبان ساخته شد: $target"
Write-Host 'یک نسخه را بیرون سرور بیمارستان نگه دارید.'
Write-Host 'بازیابی این پشتیبان: راهنمای docs/PILOT-INSTALL.fa.md بخش بازیابی.'
