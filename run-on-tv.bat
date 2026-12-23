@echo off
setlocal EnableExtensions DisableDelayedExpansion

rem ====== OPTIONAL ======
rem Leave TV empty to scan the network and choose from a list.
rem To skip the scan, write the address here, for example 192.168.1.50:5555
set "TV="
rem ======================

set "APP=com.amjad.mawaqeeti"
set "APK=app\build\outputs\apk\debug\app-debug.apk"
set "SELF=%~f0"
set "PICK=%TEMP%\mawaqeeti-tv-%RANDOM%%RANDOM%.txt"
set "LOG=%PICK%.log"
title Mawaqeeti - run on TV

rem This file must stay in the project folder, next to gradlew.bat
cd /d "%~dp0"
if not exist "gradlew.bat" goto no_project

rem --- Find the Android SDK and adb ---
if not defined ANDROID_HOME if exist "%LOCALAPPDATA%\Android\Sdk" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if exist "%ADB%" goto adb_ok
set "ADB="
for /f "delims=" %%A in ('where adb.exe 2^>nul') do if not defined ADB set "ADB=%%A"
if not defined ADB goto no_adb
:adb_ok
if not defined ANDROID_HOME for %%A in ("%ADB%\..\..") do if exist "%%~fA\platforms" set "ANDROID_HOME=%%~fA"

rem --- The Android SDK is downloaded the first time Android Studio is opened ---
if not defined ANDROID_HOME goto no_sdk
if not exist "%ANDROID_HOME%\licenses" goto no_sdk

rem --- Find Java 17, which this project needs to build ---
call :find_jdk
if defined JDK goto jdk_ok
echo.
echo Java 17 (JDK) was not found on this computer. The app cannot be built without it.
where winget.exe >nul 2>nul
if errorlevel 1 goto no_jdk
echo Press any key to install it now with winget (Eclipse Temurin 17, free),
echo or close this window to stop. Windows may ask for permission.
pause >nul
winget install -e --id EclipseAdoptium.Temurin.17.JDK --source winget
call :find_jdk
if not defined JDK goto no_jdk
:jdk_ok
set "JAVA_HOME=%JDK%"
echo Using Java: %JAVA_HOME%

"%ADB%" start-server

if defined TV goto have_tv

rem --- Scan the network and choose (PowerShell code at the end of this file) ---
:scan
set "TV="
if exist "%PICK%" del "%PICK%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$t=[IO.File]::ReadAllText($env:SELF); Invoke-Expression $t.Substring($t.LastIndexOf('#PS-PART'))"
if not exist "%PICK%" goto cancelled
set /p TV=<"%PICK%"
del "%PICK%"
if not defined TV goto cancelled

:have_tv
echo.
echo [1/4] Connecting to %TV% ...
set /a TRIES=0
:connect
"%ADB%" connect %TV%
"%ADB%" -s %TV% get-state 2>nul | findstr /b /c:"device" >nul
if not errorlevel 1 goto connected
set /a TRIES+=1
if %TRIES% geq 6 goto no_tv
echo       Waiting... if the TV shows a message, choose Allow.
ping -n 4 127.0.0.1 >nul
goto connect
:connected

echo.
echo [2/4] Building the app ...
call "%~dp0gradlew.bat" assembleDebug
if errorlevel 1 goto build_failed
if not exist "%APK%" goto build_failed

echo.
echo [3/4] Installing on the TV ...
"%ADB%" -s %TV% install -r "%APK%"
if errorlevel 1 goto install_failed

rem A TV can say Success and still not show the app, for example after it was deleted
rem from the TV in one profile only. So ask whether the profile in use really has it.
call :check_app
if defined HAS_APP goto app_ok
echo       The TV said Success but does not show the app. Repairing ...
"%ADB%" -s %TV% shell "cmd package install-existing --user $(am get-current-user) %APP%"
call :check_app
if defined HAS_APP goto app_ok
echo.
echo       The TV may still keep a hidden old copy of the app.
echo       Press any key to remove it completely and install again.
echo       This resets the app's settings on this TV. Close this window to stop.
pause >nul
"%ADB%" -s %TV% uninstall %APP%
"%ADB%" -s %TV% install "%APK%"
if errorlevel 1 goto install_failed
call :check_app
if not defined HAS_APP goto not_visible
:app_ok

rem Allow the full-screen Adhan (Display over other apps)
"%ADB%" -s %TV% shell appops set %APP% SYSTEM_ALERT_WINDOW allow
rem Let the app make itself the screensaver, for TVs without a settings page for it
"%ADB%" -s %TV% shell "pm grant --user $(am get-current-user) %APP% android.permission.WRITE_SECURE_SETTINGS" >nul 2>nul
if errorlevel 1 echo       Note: this TV did not allow the screensaver button. Everything else works.
rem Let the app wake the screen on Android 14 and newer. Older TVs may not know it, which is fine
"%ADB%" -s %TV% shell appops set %APP% TURN_SCREEN_ON allow >nul 2>nul
rem TCL TVs close the app in standby, and start it again only if both of these are allowed. Other TVs do not know them
"%ADB%" -s %TV% shell appops set %APP% APP_AUTO_START allow >nul 2>nul
"%ADB%" -s %TV% shell appops set %APP% APP_ASSOC_START allow >nul 2>nul

echo.
echo [4/4] Starting the app ...
set /a TRIES=0
:start_app
rem "am start" can report success even when it prints an error, so read what it prints
"%ADB%" -s %TV% shell am start -n %APP%/.ui.MainActivity >"%LOG%" 2>&1
findstr /c:"Starting:" "%LOG%" >nul
if errorlevel 1 goto start_retry
findstr /i /c:"Error" "%LOG%" >nul
if errorlevel 1 goto started
:start_retry
set /a TRIES+=1
if %TRIES% geq 5 goto start_failed
echo       The TV is not ready to open it yet, trying again ...
ping -n 4 127.0.0.1 >nul
goto start_app
:started
del "%LOG%" 2>nul

echo.
echo DONE. The app should be open on the TV.
pause
exit /b 0

:no_tv
echo.
echo Could not connect to %TV%.
echo - Did you choose Allow on the TV?
echo - If it uses Wireless debugging, pair it first: choose P in the list.
echo Press any key to go back to the list, or close this window.
pause >nul
goto scan
:cancelled
echo Nothing was chosen.
goto fail
:no_project
echo ERROR: gradlew.bat not found. Put this file in the project folder.
goto fail
:no_adb
echo ERROR: adb.exe not found. Install Android SDK Platform Tools:
echo https://developer.android.com/tools/releases/platform-tools
goto fail
:no_sdk
echo ERROR: The Android SDK is not ready on this computer.
echo Open Android Studio once, choose the Standard setup, accept the licenses,
echo and wait for the download to finish. Then run this file again.
goto fail
:no_jdk
echo ERROR: Java 17 is still missing. Install the Windows x64 JDK .msi from:
echo https://adoptium.net/temurin/releases/?version=17
echo Then run this file again.
goto fail
:build_failed
echo ERROR: The build failed. Nothing was installed. See the messages above.
goto fail
:install_failed
echo ERROR: Install failed. See the message above.
goto fail
:not_visible
echo.
echo ERROR: The TV accepted the app but still does not show it.
goto details
:start_failed
echo.
echo ERROR: The app was installed but did not start. Try to open it from the TV.
:details
echo ----- Details, copy these lines if you ask for help -----
type "%LOG%"
"%ADB%" -s %TV% shell "echo Android $(getprop ro.build.version.release), $(getprop ro.product.manufacturer) $(getprop ro.product.model), profile $(am get-current-user)"
"%ADB%" -s %TV% shell "pm path %APP%; dumpsys package %APP% | grep -E 'User [0-9]+:|lastUpdateTime'; pm list users | grep -c UserInfo"
echo ---------------------------------------------------------
goto fail
:fail
if exist "%LOG%" del "%LOG%"
echo.
pause
exit /b 1

rem Sets HAS_APP if the TV profile in use has the app
:check_app
set "HAS_APP="
"%ADB%" -s %TV% shell "pm list packages --user $(am get-current-user) %APP%" >"%LOG%" 2>&1
findstr /c:"package:%APP%" "%LOG%" >nul
if not errorlevel 1 set "HAS_APP=1"
exit /b 0

rem Sets JDK to the folder of an installed Java 17 JDK, or leaves it empty
:find_jdk
set "JDK="
call :look_in "%USERPROFILE%\.jdks" "*17*"
call :look_in "%ProgramFiles%\Java" "jdk-17*"
call :look_in "%ProgramFiles%\Microsoft" "jdk-17*"
call :look_in "%ProgramFiles%\Eclipse Adoptium" "jdk-17*"
if defined JDK exit /b 0
if not defined JAVA_HOME exit /b 0
set "JH=%JAVA_HOME:"=%"
if not exist "%JH%\bin\javac.exe" exit /b 0
findstr /r "JAVA_VERSION=.17" "%JH%\release" >nul 2>nul
if not errorlevel 1 set "JDK=%JH%"
exit /b 0

:look_in
if not exist "%~1" exit /b 0
for /f "delims=" %%D in ('dir /b /ad "%~1\%~2" 2^>nul') do call :check_jdk "%~1\%%D"
exit /b 0

rem Accepts a folder only if it really is a Java 17 JDK (not 11.0.17, for example)
:check_jdk
if not exist "%~1\bin\javac.exe" exit /b 0
findstr /r "JAVA_VERSION=.17" "%~1\release" >nul 2>nul
if not errorlevel 1 set "JDK=%~1"
exit /b 0

#PS-PART  Everything below is PowerShell. It only looks for devices on your own network.
$ProgressPreference = 'SilentlyContinue'
$adb = $env:ADB

function Get-LocalAddresses {
    $all = @()
    foreach ($n in [Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces()) {
        if ("$($n.OperationalStatus)" -ne 'Up' -or "$($n.NetworkInterfaceType)" -eq 'Loopback') { continue }
        $p = $n.GetIPProperties()
        $gw = @($p.GatewayAddresses | Where-Object { "$($_.Address.AddressFamily)" -eq 'InterNetwork' -and "$($_.Address)" -ne '0.0.0.0' }).Count -gt 0
        foreach ($u in $p.UnicastAddresses) {
            $ip = "$($u.Address)"
            if ("$($u.Address.AddressFamily)" -eq 'InterNetwork' -and $ip -match '^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)') {
                $all += [pscustomobject]@{ IP = $ip; Gateway = $gw }
            }
        }
    }
    $main = @($all | Where-Object { $_.Gateway })
    if ($main.Count -gt 0) { $all = $main }
    @($all | ForEach-Object { $_.IP })
}

# Returns the ip:port addresses that accept a connection
function Find-OpenPorts($hosts, $ports) {
    $jobs = foreach ($port in $ports) {
        foreach ($h in $hosts) {
            $c = New-Object Net.Sockets.TcpClient
            [pscustomobject]@{ Addr = "${h}:$port"; Client = $c; Task = $c.ConnectAsync($h, $port) }
        }
    }
    $end = (Get-Date).AddSeconds(4)
    while ((Get-Date) -lt $end -and @($jobs | Where-Object { -not $_.Task.IsCompleted }).Count -gt 0) { Start-Sleep -Milliseconds 200 }
    foreach ($j in $jobs) {
        if ("$($j.Task.Status)" -eq 'RanToCompletion') { $j.Addr }
        $j.Client.Close()
    }
}

function Get-DeviceName($ip) {
    try {
        $r = Invoke-RestMethod -Uri "http://${ip}:8008/setup/eureka_info?params=name" -TimeoutSec 2 -UseBasicParsing
        ("$($r.name)" -replace '[\x00-\x1f\x7f]', '')
    } catch { '' }
}

while ($true) {
    Write-Host ''
    Write-Host 'Scanning your network for TVs, please wait ...'
    $mine = @(Get-LocalAddresses)
    $hosts = @($mine | ForEach-Object { $_.Substring(0, $_.LastIndexOf('.')) } | Select-Object -Unique |
        ForEach-Object { $net = $_; 1..254 | ForEach-Object { "$net.$_" } } | Where-Object { $mine -notcontains $_ })

    $found = @{}    # address -> how it was found
    $cast = @{}
    foreach ($a in @(Find-OpenPorts $hosts @(5555, 8008, 8009))) {
        $ip, $port = $a -split ':'
        if ($port -eq '5555') { $found[$a] = 'network debugging' } else { $cast[$ip] = $true }
    }
    # Wireless debugging uses a changing port, which the TV announces
    foreach ($line in @(& $adb mdns services 2>$null)) {
        if ("$line" -match '_adb(-tls-connect)?\._tcp\.?\s+(\d+\.\d+\.\d+\.\d+:\d+)') {
            if ($Matches[1]) { $found[$Matches[2]] = 'wireless debugging, pair first with P' }
            elseif (-not $found.ContainsKey($Matches[2])) { $found[$Matches[2]] = 'network debugging' }
        }
    }

    $list = @($found.Keys | Sort-Object)
    $ready = @($list | ForEach-Object { ($_ -split ':')[0] })
    Write-Host ''
    if ($list.Count -gt 0) {
        Write-Host 'Devices you can choose:'
        for ($i = 0; $i -lt $list.Count; $i++) {
            $name = Get-DeviceName ($ready[$i])
            Write-Host ('  {0}) {1,-22} {2}  [{3}]' -f ($i + 1), $list[$i], $name, $found[$list[$i]])
        }
    } else {
        Write-Host 'No device with debugging turned on was found.'
    }
    $off = @($cast.Keys | Where-Object { $ready -notcontains $_ } | Sort-Object)
    if ($off.Count -gt 0) {
        Write-Host ''
        Write-Host 'Also found, but debugging looks off (a TV, or a cast speaker):'
        foreach ($ip in $off) { Write-Host ('     {0,-22} {1}' -f $ip, (Get-DeviceName $ip)) }
    }

    Write-Host ''
    Write-Host '  R) Scan again   M) Type an address   P) Pair (Wireless debugging)   Q) Quit'
    $rescan = $false
    while (-not $rescan) {
        $c = "$(Read-Host 'Your choice')".Trim()
        $pick = ''
        if ($c -match '^\d{1,3}$' -and [int]$c -ge 1 -and [int]$c -le $list.Count) { $pick = $list[[int]$c - 1] }
        elseif ($c -eq 'R') { $rescan = $true }
        elseif ($c -eq 'Q') { return }
        elseif ($c -eq 'M') {
            $a = "$(Read-Host 'Address (IP or IP:PORT)')".Trim()
            if ($a -match '^\d{1,3}(\.\d{1,3}){3}$') { $a = "${a}:5555" }
            if ($a -match '^\d{1,3}(\.\d{1,3}){3}:\d{1,5}$') { $pick = $a } else { Write-Host 'That is not a valid address.' }
        }
        elseif ($c -eq 'P') {
            Write-Host 'On the TV: Developer options, Wireless debugging, Pair using pairing code.'
            $a = "$(Read-Host 'IP:PORT shown with the code')".Trim()
            if ($a -match '^\d{1,3}(\.\d{1,3}){3}:\d{1,5}$') { & $adb pair $a; $rescan = $true } else { Write-Host 'That is not a valid address.' }
        }
        else { Write-Host 'Please type a number from the list, or R, M, P, Q.' }
        if ($pick) { [IO.File]::WriteAllText($env:PICK, "$pick`r`n"); return }
    }
}
