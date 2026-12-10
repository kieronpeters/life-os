# Shared emulator helpers for the manual verification scripts.
# Dot-source this file:  . .\tools\ui-helpers.ps1
$sdk = "C:\Users\Asus\AppData\Local\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
$serial = "emulator-5554"
$root = "C:\Users\Asus\source\repos\life-os"
$shots = "$root\docs\screenshots"

function Dump {
    for ($attempt = 0; $attempt -lt 4; $attempt++) {
        $result = & $adb -s $serial shell uiautomator dump /sdcard/ui.xml 2>&1
        if (($result -join " ").Contains("dumped to")) {
            & $adb -s $serial pull /sdcard/ui.xml "$root\ui.xml" | Out-Null
            return Get-Content "$root\ui.xml" -Raw
        }
        Start-Sleep -Milliseconds 700
    }
    throw "uiautomator dump failed four times"
}

function Find-Bounds($xml, $attr, $value) {
    $pattern = $attr + '="' + [regex]::Escape($value) + '"'
    $m = [regex]::Match($xml, $pattern)
    if (-not $m.Success) { return $null }
    # Read the bounds of the node that owns this attribute, not a neighbour's.
    $nodeStart = $xml.LastIndexOf("<node", $m.Index)
    if ($nodeStart -lt 0) { return $null }
    $nodeEnd = $xml.IndexOf("/>", $m.Index)
    if ($nodeEnd -lt 0) { return $null }
    $node = $xml.Substring($nodeStart, $nodeEnd - $nodeStart)
    $b = [regex]::Match($node, 'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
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
    return $true
}

function TapDesc($desc, $wait = 2) {
    $xml = Dump
    $p = Find-Bounds $xml "content-desc" $desc
    if (-not $p) { Write-Output "MISS desc: $desc"; return $false }
    & $adb -s $serial shell input tap $p[0] $p[1] | Out-Null
    Start-Sleep -Seconds $wait
    return $true
}

function Shot($name) {
    $target = Join-Path $shots "$name.png"
    $line = '"' + $adb + '" -s ' + $serial + ' exec-out screencap -p > "' + $target + '"'
    cmd /c $line
    Write-Output "shot $name"
}

function Launch {
    & $adb -s $serial shell am start -n "com.lifeos.hub/com.lifeos.hub.MainActivity" | Out-Null
    Start-Sleep -Seconds 3
}

function ForegroundActivity {
    $out = & $adb -s $serial shell dumpsys activity activities | Select-String -Pattern "mResumedActivity" | Select-Object -First 1
    return ($out -join " ")
}

function HasText($text) {
    $xml = Dump
    return $xml.Contains('text="' + $text + '"')
}
