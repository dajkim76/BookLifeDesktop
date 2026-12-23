@echo off
setlocal
cd /d "%~dp0"

if not exist "..\BookLife\gsync-core\src\main\kotlin" (
    echo Error: ..\BookLife\gsync-core\src\main\kotlin not found.
    echo Clone the BookLife repository next to this directory before building.
    exit /b 1
)

if not exist "local.properties" (
    echo Warning: local.properties not found.
    echo Set google.oauth.clientId, google.oauth.clientSecret, and PROXY_HMAC_SECRET before release builds.
)

call gradlew.bat :desktopApp:packageReleaseMsi
if errorlevel 1 exit /b %errorlevel%

echo.
echo Windows release output:
dir /b output\BookLife-*.msi 2>nul
if exist "output\appcast_win.json" (
    echo   JSON: output\appcast_win.json
    type output\appcast_win.json
)
