@echo off
rem Installs Glass Launcher on a Google TV over Wi-Fi and turns on everything it needs.
rem Usage: setup-tv.bat TV_IP:PORT   (the IP and port shown under Wireless debugging on the TV)
setlocal
set ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe
set PKG=com.glass.launcher
set SVC=com.glass.launcher/com.glass.launcher.service.HomeOverrideService
if "%~1"=="" (
  echo Usage: setup-tv.bat TV_IP:PORT
  exit /b 1
)
"%ADB%" connect %1
"%ADB%" -s %1 install -r app\build\outputs\apk\debug\app-debug.apk || exit /b 1
"%ADB%" -s %1 shell appops set %PKG% GET_USAGE_STATS allow
"%ADB%" -s %1 shell pm grant %PKG% com.android.providers.tv.permission.READ_EPG_DATA
for /f "delims=" %%A in ('"%ADB%" -s %1 shell settings get secure enabled_accessibility_services') do set CUR=%%A
if "%CUR%"=="null" set CUR=
set NEW=%SVC%
if defined CUR set NEW=%CUR%:%SVC%
echo %CUR% | find "%SVC%" >nul && set NEW=
if defined NEW "%ADB%" -s %1 shell settings put secure enabled_accessibility_services "%NEW%"
"%ADB%" -s %1 shell settings put secure accessibility_enabled 1
"%ADB%" -s %1 shell am start -n %PKG%/.MainActivity
echo Done. Press Home on the remote.
