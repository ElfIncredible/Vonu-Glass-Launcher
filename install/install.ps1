<#
Vonu Glass Launcher installer for Windows. No Android Studio needed.

It downloads Google's adb tool if you don't have it, pairs with your TV over Wi-Fi, downloads the latest
signed release from GitHub, checks it, installs it and sets it up.

  powershell -ExecutionPolicy Bypass -File install.ps1 -Tv 192.168.1.20:41235 -Pair 192.168.1.20:37099 -Code 123456

On the TV first: Settings > System > About > press OK on "Android TV OS build" 7 times, then
Settings > System > Developer options > turn on Wireless debugging. Open Wireless debugging:
  -Tv    the "IP address & Port" shown there
  -Pair  the IP address & Port shown after "Pair device with pairing code"
  -Code  the 6-digit code shown with it (only needed the first time)

Options:
  -ReplaceStockHome   switch off the Google TV home app, so Home always opens Vonu
                      (undo any time: Vonu > Settings > Restore stock launcher)
  -Apk FILE           install this APK instead of downloading the latest release
  -Reinstall          uninstall an older Vonu Glass Launcher first if the update is refused
  -Uninstall          remove Vonu Glass Launcher and switch the Google TV home app back on
#>
param(
    [string]$Tv = "",
    [string]$Pair = "",
    [string]$Code = "",
    [string]$Apk = "",
    [switch]$ReplaceStockHome,
    [switch]$Reinstall,
    [switch]$Uninstall
)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$Repo = "ElfIncredible/Vonu-Glass-Launcher"
$Pkg = "com.glass.launcher"
$Svc = "$Pkg/$Pkg.service.HomeOverrideService"
$Listener = "$Pkg/$Pkg.service.MediaWatcher"
$StockHome = "com.google.android.apps.tv.launcherx"
$Tools = Join-Path $env:USERPROFILE ".vonu-glass\tools"

function Say($text) { Write-Host ""; Write-Host $text -ForegroundColor Cyan }
function Fail($text) { Write-Host ""; Write-Host "Stopped: $text" -ForegroundColor Red; exit 1 }

$addr = '^\d{1,3}(\.\d{1,3}){3}:\d{2,5}$'
if ($Tv -and $Tv -notmatch $addr) { Fail "-Tv should look like 192.168.1.20:41235" }
if ($Pair -and $Pair -notmatch $addr) { Fail "-Pair should look like 192.168.1.20:37099" }
if ($Code -and $Code -notmatch '^\d{6}$') { Fail "-Code should be the 6 digits shown on the TV" }

# 1. adb
Say "1/6  Getting adb"
$adbCmd = Get-Command adb -ErrorAction SilentlyContinue
$sdkAdb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$ownAdb = Join-Path $Tools "platform-tools\adb.exe"
if ($adbCmd) { $Adb = $adbCmd.Source }
elseif (Test-Path $sdkAdb) { $Adb = $sdkAdb }
elseif (Test-Path $ownAdb) { $Adb = $ownAdb }
else {
    New-Item -ItemType Directory -Force -Path $Tools | Out-Null
    $zip = Join-Path $Tools "platform-tools.zip"
    Write-Host "Downloading Android platform-tools from Google..."
    Invoke-WebRequest "https://dl.google.com/android/repository/platform-tools-latest-windows.zip" -OutFile $zip -UseBasicParsing
    Expand-Archive -Path $zip -DestinationPath $Tools -Force
    Remove-Item $zip
    $Adb = $ownAdb
}
Write-Host "Using $Adb"

function Run([string[]]$argv) {
    # adb writes progress to stderr; in Windows PowerShell that must not count as an error.
    $ErrorActionPreference = "Continue"
    $out = & $Adb @argv 2>&1 | ForEach-Object { "$_" } | Out-String
    return $out.Trim()
}

# 2. Pair and connect
Say "2/6  Connecting to the TV"
if ($Pair -and $Code) {
    $o = Run @("pair", $Pair, $Code); Write-Host $o
    if ($o -notmatch "Successfully paired") { Fail "Pairing failed. Open 'Pair device with pairing code' on the TV again and use the new code and port." }
}
if ($Tv) {
    $o = Run @("connect", $Tv); Write-Host $o
    if ($o -notmatch "connected to|already connected") { Fail "Could not connect to $Tv. Check Wireless debugging is on and the IP and port match the TV." }
}
$devices = (Run @("devices")) -split "`r?`n" | Select-Object -Skip 1 | Where-Object { $_ -match "\tdevice$" }
if (-not $devices) { Fail "No TV found. Give -Tv (and the first time -Pair and -Code) from the TV's Wireless debugging screen." }
if ($Tv) { $Target = @("-s", $Tv) }
elseif (@($devices).Count -eq 1) { $Target = @() }
else { Fail "More than one device is connected. Say which one with -Tv." }

function Tv([string[]]$argv) { return Run ($Target + $argv) }
function TvShell([string]$command) { return Run ($Target + @("shell", $command)) }

$model = TvShell "getprop ro.product.model"
Write-Host "Connected to: $model"

if ($Uninstall) {
    Say "Removing Vonu Glass Launcher"
    TvShell "pm enable $StockHome" | Out-Null
    Write-Host (Tv @("uninstall", $Pkg))
    Say "Done. The Google TV home screen is back."
    exit 0
}

# 3. The app
Say "3/6  Getting the app"
if (-not $Apk) {
    $work = Join-Path $env:TEMP ("vonu-" + [guid]::NewGuid().ToString("N"))
    New-Item -ItemType Directory -Force -Path $work | Out-Null
    $Apk = Join-Path $work "vonu-glass-launcher.apk"
    $base = "https://github.com/$Repo/releases/latest/download"
    try {
        Invoke-WebRequest "$base/vonu-glass-launcher.apk" -OutFile $Apk -UseBasicParsing
        Invoke-WebRequest "$base/vonu-glass-launcher.apk.sha256" -OutFile "$Apk.sha256" -UseBasicParsing
    } catch { Fail "Could not download the app from GitHub Releases." }
    $want = ((Get-Content "$Apk.sha256" -Raw).Trim() -split '\s+')[0].ToLower()
    $got = (Get-FileHash $Apk -Algorithm SHA256).Hash.ToLower()
    if ($want -ne $got) { Fail "The download does not match its checksum. Nothing was installed." }
    Write-Host "Downloaded and verified the latest release."
}
if (-not (Test-Path $Apk)) { Fail "APK not found: $Apk" }

# 4. Install
Say "4/6  Installing"
$o = Tv @("install", "-r", $Apk); Write-Host $o
if ($o -match "INSTALL_FAILED_UPDATE_INCOMPATIBLE") {
    if (-not $Reinstall) { Fail "An older Vonu Glass Launcher signed by someone else is on the TV. Run again with -Reinstall to replace it (its settings are reset)." }
    Write-Host (Tv @("uninstall", $Pkg))
    $o = Tv @("install", $Apk); Write-Host $o
}
if ($o -notmatch "Success") { Fail "The TV refused the install (see the message above)." }

# 5. Access and Home
Say "5/6  Setting it up"
TvShell "appops set $Pkg GET_USAGE_STATS allow" | Out-Null
TvShell "appops set $Pkg ACCESS_RESTRICTED_SETTINGS allow" | Out-Null
TvShell "pm grant $Pkg android.permission.DUMP" | Out-Null
TvShell "pm grant $Pkg android.permission.WRITE_SECURE_SETTINGS" | Out-Null
TvShell "cmd notification allow_listener $Listener" | Out-Null
$cur = (TvShell "settings get secure enabled_accessibility_services").Trim()
if (-not $cur -or $cur -eq "null") { $new = $Svc }
elseif ((":$cur:").Contains(":$Svc:")) { $new = $cur }
else { $new = "${cur}:$Svc" }
TvShell "settings put secure enabled_accessibility_services $new" | Out-Null
TvShell "settings put secure accessibility_enabled 1" | Out-Null
TvShell "cmd role add-role-holder android.app.role.HOME $Pkg" | Out-Null
if ($ReplaceStockHome) {
    $o = TvShell "pm disable-user --user 0 $StockHome"
    if ($o -match "disabled") { Write-Host "Google TV home switched off (undo: Vonu > Settings > Restore stock launcher)." }
    else { Write-Host "Could not switch off the Google TV home app; Vonu still opens on Home through its helper." }
}

# 6. Open it
Say "6/6  Opening Vonu Glass Launcher"
TvShell "am start -n $Pkg/.MainActivity" | Out-Null

Write-Host @"

Installed. One last step on the TV, needed once:
  Settings > System > Accessibility > Vonu Glass Launcher Home button > turn it Off, then On.
  If it says the setting is restricted: Settings > Apps > Vonu Glass Launcher > menu > Allow restricted settings,
  then try again.
This lets Home open Vonu and lets each app's preview show what you last watched.

To bring back the Google TV home screen: Vonu > Settings > Restore stock launcher.
"@
