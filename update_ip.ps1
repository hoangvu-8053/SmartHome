# Script tự động cập nhật IP máy tính vào ArduinoManager.kt
# Chạy script này mỗi khi đổi mạng WiFi

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Cap nhat IP may tinh cho Android App" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host ""

# Lay IP may tinh
$ipAddress = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object {$_.InterfaceAlias -notlike "*Loopback*" -and $_.IPAddress -notlike "169.254.*"} | Select-Object -First 1).IPAddress

if (-not $ipAddress) {
    Write-Host "Khong tim thay IP may tinh!" -ForegroundColor Red
    exit 1
}

Write-Host "Tim thay IP may tinh: $ipAddress" -ForegroundColor Green
Write-Host ""

# Duong dan file can cap nhat
$filePath = "app\src\main\java\com\example\ngdngnhthngminh\service\ArduinoManager.kt"

if (-not (Test-Path $filePath)) {
    Write-Host "Khong tim thay file: $filePath" -ForegroundColor Red
    exit 1
}

# Đọc nội dung file
$content = Get-Content $filePath -Raw

# Tìm và thay thế IP cũ bằng IP mới
# Pattern: private const val TCP_BRIDGE_HOST = "IP_ADDRESS"
$pattern = 'private const val TCP_BRIDGE_HOST = "([0-9.]+)"'
$replacement = "private const val TCP_BRIDGE_HOST = `"$ipAddress`""

if ($content -match $pattern) {
    $oldIp = $matches[1]
    Write-Host "IP cu: $oldIp" -ForegroundColor Yellow
    Write-Host "IP moi: $ipAddress" -ForegroundColor Green
    
    if ($oldIp -eq $ipAddress) {
        Write-Host "IP da dung, khong can cap nhat!" -ForegroundColor Green
    } else {
        # Thay thế IP
        $newContent = $content -replace $pattern, $replacement
        Set-Content -Path $filePath -Value $newContent -NoNewline -Encoding UTF8
        Write-Host "Da cap nhat IP thanh cong!" -ForegroundColor Green
    }
} else {
    Write-Host "Khong tim thay pattern IP trong file!" -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "Hoan tat! Bay gio rebuild app trong Android Studio" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

