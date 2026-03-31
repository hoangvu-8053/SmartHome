@echo off
REM Script tự động cập nhật IP máy tính vào ArduinoManager.kt
REM Chạy script này mỗi khi đổi mạng WiFi

echo ==========================================
echo Cap nhat IP may tinh cho Android App
echo ==========================================
echo.

REM Chạy PowerShell script
powershell.exe -ExecutionPolicy Bypass -File "%~dp0update_ip.ps1"

pause



