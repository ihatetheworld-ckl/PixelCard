param([Parameter(Mandatory=$true)][string]$Adb, [Parameter(Mandatory=$true)][string]$Serial)
$ErrorActionPreference = 'Stop'
$outputDirectory = Join-Path (Split-Path -Parent $PSScriptRoot) 'diagnostics/private'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
function Invoke-Adb([string[]]$Arguments) {
    & $Adb -s $Serial @Arguments
    if ($LASTEXITCODE -ne 0) { throw "ADB command failed: $($Arguments[0])" }
}
function Read-Ui([string]$Name) {
    Invoke-Adb @('shell', 'uiautomator', 'dump', '/data/local/tmp/pixelcard-hce-test.xml') | Out-Null
    $file = Join-Path $outputDirectory "$Name.xml"
    Invoke-Adb @('pull', '/data/local/tmp/pixelcard-hce-test.xml', $file) | Out-Null
    [xml]$xml = Get-Content -LiteralPath $file
    return $xml
}
function Tap-Text([xml]$Ui, [string]$Text) {
    $node = $Ui.SelectNodes('//node') | Where-Object { $_.package -eq 'dev.pixelcard' -and $_.text -eq $Text } | Select-Object -First 1
    if (!$node -or $node.bounds -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') { throw "Expected app control missing: $Text. Unlock the device first." }
    $x = [int](([int]$Matches[1] + [int]$Matches[3]) / 2)
    $y = [int](([int]$Matches[2] + [int]$Matches[4]) / 2)
    Invoke-Adb @('shell', 'input', 'tap', "$x", "$y") | Out-Null
}
function Assert-Unregistered([string]$Name) {
    $file = Join-Path $outputDirectory "$Name.txt"
    # Activity pause and NFC service registry updates are asynchronous.
    for ($attempt = 0; $attempt -lt 10; $attempt++) {
        Invoke-Adb @('shell', 'dumpsys', 'nfc') | Set-Content -LiteralPath $file
        if (!(Select-String -LiteralPath $file -Pattern 'ComponentInfo\{dev.pixelcard/dev.pixelcard.TestApduService' -Quiet)) { break }
        Start-Sleep -Milliseconds 300
    }
    if (Select-String -LiteralPath $file -Pattern 'ComponentInfo\{dev.pixelcard/dev.pixelcard.TestApduService' -Quiet) { throw "Test HCE still registered: $Name" }
    Write-Output "PASS: $Name — test HCE unregistered"
}
# Start in the foreground lab. Uses only PixelCard UI controls.
Invoke-Adb @('shell', 'am', 'start', '-n', 'dev.pixelcard/.MainActivity') | Out-Null
$ui = Read-Ui 'hce-before-stop'
if (@($ui.SelectNodes('//node') | Where-Object { $_.package -eq 'dev.pixelcard' -and $_.text -eq '开始使用测试卡' }).Count -gt 0) {
    Tap-Text $ui '开始使用测试卡'
    $ui = Read-Ui 'hce-initial-start'
}
Tap-Text $ui '停止测试卡'
$ui = Read-Ui 'hce-after-stop'
Assert-Unregistered 'hce-manual-stop'
Tap-Text $ui '开始使用测试卡'
$ui = Read-Ui 'hce-before-background'
Tap-Text $ui '停止测试卡' # Confirm the active button exists; exercise repeated start/stop too.
$ui = Read-Ui 'hce-repeated-stop'
Tap-Text $ui '开始使用测试卡'
$ui = Read-Ui 'hce-active-for-background'
Invoke-Adb @('shell', 'input', 'keyevent', 'KEYCODE_HOME') | Out-Null
Assert-Unregistered 'hce-background-stop'
Invoke-Adb @('shell', 'am', 'start', '-n', 'dev.pixelcard/.MainActivity') | Out-Null
$ui = Read-Ui 'hce-resumed'
if (@($ui.SelectNodes('//node') | Where-Object { $_.package -eq 'dev.pixelcard' -and $_.text -eq '测试卡已停止' }).Count -eq 0) {
    throw 'Return unexpectedly resumed the test session'
}
Write-Output 'PASS: return requires manual start'
Tap-Text $ui '开始使用测试卡'
$ui = Read-Ui 'hce-timeout-started'
Write-Output 'Timeout session started; verify unregistering after 120 seconds. No RF test performed.'
