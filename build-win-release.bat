@echo off
setlocal
cd /d "%~dp0"

call gradlew.bat :desktopApp:packageReleaseMsi
if errorlevel 1 exit /b %errorlevel%

echo.
echo Windows release MSI output:
dir /s /b desktopApp\build\compose\binaries\*.msi
