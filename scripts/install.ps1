# نصب یک‌کلیکی نگهدار سلامت روی سرور بیمارستان (ویندوز) — گام ۲۰
# پیش‌نیاز Docker را بررسی می‌کند، اگر .env نباشد از نمونه می‌سازد و
# رمز دیتابیس و راز JWT را تصادفی می‌گذارد (بدون چاپ در خروجی)،
# سرویس‌ها را بالا می‌آورد و سلامت بک‌اند را بررسی می‌کند.
# اجرا در PowerShell:  .\scripts\install.ps1
# حالت بررسی بدون نصب:  .\scripts\install.ps1 -DryRun
param([switch]$DryRun)

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

Write-Host '== نگهدار سلامت: نصب پایلوت بیمارستان =='

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Write-Host 'خطا: Docker روی این سرور نیست. اول Docker Desktop را نصب و روشن کنید: https://docs.docker.com/get-docker/'
    exit 1
}
docker compose version | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host 'خطا: Docker Compose (نسخه ۲) پیدا نشد. Docker را به‌روز کنید.'
    exit 1
}
Write-Host 'Docker و Docker Compose آماده است.'

function New-RandomSecret {
    # ۳۲ بایت تصادفی به‌صورت hex؛ مقدار هرگز چاپ نمی‌شود.
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
    return ($bytes | ForEach-Object { $_.ToString('x2') }) -join ''
}

if (Test-Path '.env') {
    Write-Host 'فایل .env از قبل هست؛ همان استفاده می‌شود (رمزها دست نمی‌خورند).'
} elseif ($DryRun) {
    Write-Host '[بررسی خشک] .env ساخته می‌شد: رمز دیتابیس و JWT_SECRET تصادفی و امن، بدون چاپ در خروجی.'
} else {
    $dbPassword = New-RandomSecret
    $jwtSecret = New-RandomSecret
    $content = Get-Content '.env.example' -Raw
    $content = $content -replace '(?m)^POSTGRES_PASSWORD=.*$', "POSTGRES_PASSWORD=$dbPassword"
    $content = $content -replace '(?m)^JWT_SECRET=.*$', "JWT_SECRET=$jwtSecret"
    Set-Content -Path '.env' -Value $content -Encoding utf8 -NoNewline
    $dbPassword = $null
    $jwtSecret = $null
    Write-Host 'فایل .env با رمزهای تصادفی امن ساخته شد (رمزها در خروجی چاپ نشدند).'
    Write-Host 'از فایل .env یک نسخه امن بیرون سرور نگه دارید؛ بدون آن بازیابی دیتابیس ممکن نیست.'
}

if ($DryRun) {
    Write-Host '[بررسی خشک] دستور اجرا می‌شد: docker compose up -d --build'
    Write-Host '[بررسی خشک] بعد سلامت http://localhost:8080/api/health بررسی و نشانی ورود چاپ می‌شد.'
    exit 0
}

Write-Host 'در حال ساخت و بالا آوردن سرویس‌ها (بار اول چند دقیقه طول می‌کشد)…'
docker compose up -d --build
if ($LASTEXITCODE -ne 0) {
    Write-Host 'خطا: بالا آوردن سرویس‌ها انجام نشد. لاگ را ببینید: docker compose logs'
    exit 1
}

Write-Host 'در انتظار آماده شدن بک‌اند…'
$ready = $false
foreach ($i in 1..60) {
    try {
        $health = Invoke-RestMethod -Uri 'http://localhost:8080/api/health' -TimeoutSec 3
        if ($health.status -eq 'UP') { $ready = $true; break }
    } catch {
        Start-Sleep -Seconds 5
    }
}
if (-not $ready) {
    Write-Host 'هشدار: بک‌اند در ۵ دقیقه آماده نشد. لاگ را ببینید: docker compose logs backend'
    exit 1
}

Write-Host ''
Write-Host 'نگهدار سلامت بالا آمد.'
Write-Host 'نشانی ورود روی همین سرور: http://localhost'
Write-Host 'از رایانه‌های شبکه بیمارستان با آی‌پی ثابت سرور وارد شوید: http://<آی‌پی-سرور>'
Write-Host 'ورود اول: کاربر admin با رمز 123456 — بلافاصله رمز را عوض کنید و مدیر دوم بسازید.'
Write-Host 'بعد از ورود، چک‌لیست «آماده‌سازی پایلوت» را از منوی مدیریت کامل کنید.'
