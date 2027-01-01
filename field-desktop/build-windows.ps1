# ساخت برنامه exe میدانی نگهدار سلامت برای ویندوز (بدون نصب روی پی‌سی مقصد)
$env:GOOS = "windows"
$env:GOARCH = "amd64"
$env:CGO_ENABLED = "0"
go build -trimpath -ldflags "-s -w" -o negahdar-field.exe .
Write-Host "negahdar-field.exe ساخته شد."
