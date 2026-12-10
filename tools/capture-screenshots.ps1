$ErrorActionPreference = "Stop"
$sdk = "C:\Users\Asus\AppData\Local\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
$serial = "emulator-5554"
$root = "C:\Users\Asus\source\repos\life-os"
$shots = "$root\docs\screenshots"
New-Item -ItemType Directory -Force -Path $shots | Out-Null
Set-Location $root

function Dump {
    & $adb -s $serial shell uiautomator dump /sdcard/ui.xml | Out-Null
    & $adb -s $serial pull /sdcard/ui.xml "$root\ui.xml" | Out-Null
    return Get-Content "$root\ui.xml" -Raw
}

function Find-Bounds($xml, $attr, $value) {
    $pattern = $attr + '="' + [regex]::Escape($value) + '"'
    $m = [regex]::Match($xml, $pattern)
    if (-not $m.Success) { return $null }
    $start = [Math]::Max(0, $m.Index - 260)
    $sub = $xml.Substring($start, [Math]::Min(700, $xml.Length - $start))
    $b = [regex]::Match($sub, 'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
    if (-not $b.Success) { return $null }
    $x = [int]( ([int]$b.Groups[1].Value + [int]$b.Groups[3].Value) / 2 )
    $y = [int]( ([int]$b.Groups[2].Value + [int]$b.Groups[4].Value) / 2 )
    return @($x, $y)
}

function TapText($text, $wait = 2) {
    $xml = Dump
    $p = Find-Bounds $xml "text" $text
    if (-not $p) {
        & $adb -s $serial shell input swipe 540 1850 540 950 260 | Out-Null
        Start-Sleep -Milliseconds 500
        $xml = Dump
        $p = Find-Bounds $xml "text" $text
    }
    if (-not $p) { Write-Output "MISS text: $text"; return $false }
    & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null
    Start-Sleep -Seconds $wait
    Write-Output "tap text '$text' at $($p[0]),$($p[1])"
    return $true
}

function TapDesc($desc, $wait = 2) {
    $xml = Dump
    $p = Find-Bounds $xml "content-desc" $desc
    if (-not $p) { Write-Output "MISS desc: $desc"; return $false }
    & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null
    Start-Sleep -Seconds $wait
    Write-Output "tap desc '$desc' at $($p[0]),$($p[1])"
    return $true
}

function Shot($name) {
    # cmd handles the binary redirection; PowerShell 5.1 would re-encode the bytes.
    $target = Join-Path $shots "$name.png"
    $line = '"' + $adb + '" -s ' + $serial + ' exec-out screencap -p > "' + $target + '"'
    cmd /c $line
    Write-Output "shot $name"
}

# ---- onboarding
Shot "onboarding-welcome"
$xml = Dump
$p = Find-Bounds $xml "text" "Get started"
if ($p) { & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null; Start-Sleep -Seconds 2 }
Shot "onboarding-connect"
TapText "Continue" 2 | Out-Null
Shot "onboarding-import"
TapText "Import and continue" 3 | Out-Null
Start-Sleep -Seconds 4
Shot "dashboard"

# ---- sync
TapDesc "Sync" 2 | Out-Null
Shot "sync-before"
TapText "Sync all" 6 | Out-Null
Shot "sync-after"
& $adb -s $serial shell input swipe 540 1800 540 700 300 | Out-Null
Start-Sleep -Seconds 1
Shot "sync-history"

# ---- approvals with a pending proposal
TapDesc "Dashboard" 2 | Out-Null
TapDesc "My Day" 3 | Out-Null
Shot "my-day"
$xml = Dump
$row = Find-Bounds $xml "text" "Team meeting"
if ($row) {
    # The overflow menu sits at the right edge of the reminder card.
    & $adb -s $serial shell input tap 960 $($row[1]) | Out-Null
    Start-Sleep -Milliseconds 900
    TapText "Send to Todo Planner" 2 | Out-Null
}
Start-Sleep -Seconds 1
TapDesc "Dashboard" 2 | Out-Null
Shot "dashboard-with-reminder"
TapDesc "Approvals" 3 | Out-Null
Shot "approvals-pending"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2

# ---- feature screens from the dashboard
TapText "Fitness" 3 | Out-Null
Shot "fitness"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2
TapText "Expenses" 3 | Out-Null
Shot "expenses"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2
$xml = Dump
$p = Find-Bounds $xml "text" "Shopping"
if ($p) { & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null }
Start-Sleep -Seconds 3
Shot "shopping"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2
$xml = Dump
$p = Find-Bounds $xml "text" "Portfolio"
if ($p) { & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null }
Start-Sleep -Seconds 3
Shot "portfolio"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2

# ---- my day + services
TapDesc "My Day" 3 | Out-Null
TapDesc "Services" 3 | Out-Null
Shot "services"
TapText "Scan installed services" 4 | Out-Null
Shot "services-scanned"

# ---- settings, notes, light theme
TapDesc "Dashboard" 2 | Out-Null
TapDesc "Settings" 3 | Out-Null
Shot "settings"
TapText "Notes" 3 | Out-Null
Shot "notes"
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 2
# Scroll back to the top of Settings to reach the appearance controls.
& $adb -s $serial shell input swipe 540 900 540 1900 300 | Out-Null
Start-Sleep -Milliseconds 600
& $adb -s $serial shell input swipe 540 900 540 1900 300 | Out-Null
Start-Sleep -Milliseconds 600
$xml = Dump
$p = Find-Bounds $xml "text" "Light"
if ($p) { & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null }
Start-Sleep -Seconds 2
& $adb -s $serial shell input keyevent 4 | Out-Null
Start-Sleep -Seconds 3
Shot "dashboard-light"
Write-Output "walkthrough complete"
