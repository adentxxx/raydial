# Raydial installer for Windows. Needs adb (Android platform-tools).
#   powershell -ExecutionPolicy Bypass -File raydial.ps1 install 192.168.1.50   install or update
#   powershell -ExecutionPolicy Bypass -File raydial.ps1 home    192.168.1.50   make the Home button open Raydial
#   powershell -ExecutionPolicy Bypass -File raydial.ps1 undo    192.168.1.50   bring the stock home screen back and remove Raydial
#   powershell -ExecutionPolicy Bypass -File raydial.ps1 report  192.168.1.50   collect a device report for GitHub
param([string]$Cmd = "", [string]$Ip = "")
Set-Location $PSScriptRoot
$App = "io.github.adentxxx.raydial"
# Stock home screens that are safe to switch off and on again. Anything else is never touched.
$Known = @("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher", "com.google.android.tungsten.setupwraith")

if (@("install", "home", "undo", "report") -notcontains $Cmd -or -not $Ip) {
  Write-Host "Usage: raydial.ps1 install|home|undo|report 192.168.1.50"; exit 1
}
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
  Write-Host "adb not found. Install Android platform-tools and add the folder to PATH: https://developer.android.com/tools/releases/platform-tools"; exit 1
}
if ($Ip -like "*:*") { $Dev = $Ip } else { $Dev = "${Ip}:5555" }
adb connect $Dev | Out-Null
function Sh([string]$Line) { @(adb -s $Dev shell $Line) | ForEach-Object { "$_".TrimEnd("`r") } }
if ("$(adb -s $Dev get-state)".Trim() -ne "device") { Write-Host "No connection to $Dev. Turn on USB/network debugging and accept the request on the TV."; exit 1 }

function Installed { @(Sh "pm list packages $App") -contains "package:$App" }
function HomeApp { $l = @(Sh "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME"); if ($l.Count) { ("" + $l[-1]).Split("/")[0] } else { "" } }
function Works { Sh "input keyevent KEYCODE_HOME" | Out-Null; Start-Sleep 4; [bool](@(Sh "dumpsys activity activities") | Where-Object { $_ -match "ResumedActivity" -and $_.Contains("$App/") }) }
function SetHome { Sh "cmd package set-home-activity $App/.Main" | Out-Null }
function Restore { foreach ($p in $Known) { if (@(Sh "pm list packages -d $p") -contains "package:$p") { Sh "pm enable --user 0 $p" | Out-Null; Write-Host "  switched on again: $p" } } }

if ($Cmd -ne "install" -and $Cmd -ne "undo" -and -not (Installed)) { Write-Host "Install it first: raydial.ps1 install $Ip"; exit 1 }
switch ($Cmd) {
  "install" {
    $Apk = Get-ChildItem -Filter "raydial*.apk" | Sort-Object Name | Select-Object -Last 1
    if (-not $Apk) { Write-Host "Put the raydial .apk next to this script."; exit 1 }
    adb -s $Dev install -r $Apk.FullName
    if ($LASTEXITCODE -ne 0) { Write-Host "Not installed. If the error is VERIFICATION_FAILURE, look at the TV: Play Protect may be asking for permission."; exit 1 }
    Sh "am start -n $App/.Main" | Out-Null
    Write-Host "Installed and opened. If you like it, run: raydial.ps1 home $Ip"
  }
  "home" {
    SetHome; if (Works) { Write-Host "OK: the Home button opens Raydial."; exit 0 }
    foreach ($i in 1..3) {
      $p = HomeApp
      if ($Known -notcontains $p) { Write-Host "The Home button is held by '$p'. This script does not know it and will not touch it. Please open a device report on GitHub."; Restore; exit 1 }
      $a = Read-Host "The Home button is held by $p. Switch it off? It is not deleted, 'undo' brings it back. [y/N]"
      if ($a -notmatch "^(y|yes)$") { Restore; Write-Host "Nothing changed."; exit 1 }
      Sh "pm disable-user --user 0 $p" | Out-Null; SetHome
      if (Works) { Write-Host "OK: the Home button opens Raydial."; exit 0 }
    }
    Restore; Write-Host "Did not work, the stock home screen is back."; exit 1
  }
  "undo" {
    Restore; adb -s $Dev uninstall $App | Out-Null; Sh "input keyevent KEYCODE_HOME" | Out-Null
    Write-Host "Done: the stock home screen is back, Raydial is removed."
  }
  "report" {
    Write-Host "Restarting Raydial..."; Sh "am force-stop $App" | Out-Null; adb -s $Dev logcat -c; Sh "am start -n $App/.Main" | Out-Null; Start-Sleep 8
    Sh "dumpsys gfxinfo $App reset" | Out-Null; Write-Host "Now press left and right on the remote for 15 seconds..."; Start-Sleep 15
    $mem = "$(@(Sh 'cat /proc/meminfo') | Where-Object { $_ -match 'MemTotal' } | Select-Object -First 1)" -replace "\D", ""
    $out = @(
      "Device:  $(Sh 'getprop ro.product.manufacturer') $(Sh 'getprop ro.product.model')"
      "Android: $(Sh 'getprop ro.build.version.release') (SDK $(Sh 'getprop ro.build.version.sdk')), $(Sh 'getprop ro.product.cpu.abi')"
      "Memory:  $([math]::Floor([double]('0' + $mem) / 1024)) MB"
      "Screen:  $((@(Sh 'wm size')[-1]) -replace '.*: ', '')"
      "Raydial: $((@(Sh "dumpsys package $App") | Where-Object { $_ -match 'versionName' } | Select-Object -First 1) -replace '.*=', '')"
      "Home:    $(HomeApp)"
      "--- log"
      @(adb -s $Dev logcat -d -v brief -s Raydial:V) | Where-Object { $_ -match "Raydial" } | Select-Object -Last 20
      "--- frames"
      @(Sh "dumpsys gfxinfo $App") | Where-Object { $_ -match "Total frames|Janky frames:|percentile" } | Select-Object -First 6
    )
    $out | Set-Content -Encoding UTF8 raydial-report.txt; $out | Write-Host
    Write-Host ""; Write-Host "Saved to raydial-report.txt. It has no IP address, serial number, accounts or list of apps."
  }
}
