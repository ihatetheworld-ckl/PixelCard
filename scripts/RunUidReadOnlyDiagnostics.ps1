param([Parameter(Mandatory=$true)][string]$Adb, [Parameter(Mandatory=$true)][string]$Serial)
$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path -Parent $PSScriptRoot
$outputDirectory = Join-Path $projectDirectory 'diagnostics/private/uidlab'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
function Invoke-Adb([string[]]$Arguments) {
    $output = & $Adb -s $Serial @Arguments
    if ($LASTEXITCODE -ne 0) { throw "ADB command failed: $($Arguments[0])" }
    return $output
}
function Collect-Probe([string]$Name) {
    $instrumentation = Invoke-Adb @('shell', 'am', 'instrument', '-w', 'dev.pixelcard.uidlab.test/androidx.test.runner.AndroidJUnitRunner')
    $instrumentation | Set-Content -LiteralPath (Join-Path $outputDirectory "$Name-test.txt")
    if (($instrumentation -join "`n") -notmatch 'OK \(1 test\)') { throw "Diagnostic instrumentation failed: $Name" }
    Invoke-Adb @('shell', 'run-as', 'dev.pixelcard.uidlab', 'cat', 'no_backup/readonly-report.json') |
        Set-Content -LiteralPath (Join-Path $outputDirectory "$Name.json")
}
# User explicitly approved this isolated package's temporary privilege for READ-ONLY diagnostics.
# This script never sets NFC parameters, calls emulation or raw NCI, or writes settings.
Invoke-Adb @('shell', 'dumpsys', 'nfc') | Set-Content -LiteralPath (Join-Path $outputDirectory 'nfc-before.txt')
Invoke-Adb @('install', '-r', (Join-Path $projectDirectory 'uidlab/build/outputs/apk/debug/uidlab-debug.apk'))
Invoke-Adb @('install', '-r', (Join-Path $projectDirectory 'uidlab/build/outputs/apk/androidTest/debug/uidlab-debug-androidTest.apk'))
$privilegeAttempted = $false
try {
    Collect-Probe 'before-grant'
    $privilegeAttempted = $true
    Invoke-Adb @('shell', 'pm', 'grant', 'dev.pixelcard.uidlab', 'android.permission.WRITE_SECURE_SETTINGS')
    Collect-Probe 'with-grant'
} finally {
    if ($privilegeAttempted) {
        # Runs even if a getter, instrumentation or report collection fails.
        Invoke-Adb @('shell', 'pm', 'revoke', 'dev.pixelcard.uidlab', 'android.permission.WRITE_SECURE_SETTINGS')
    }
}
Collect-Probe 'after-revoke'
$after = Get-Content -LiteralPath (Join-Path $outputDirectory 'after-revoke.json') -Raw | ConvertFrom-Json
if ($after.writeSecureSettingsGranted) { throw 'Privilege revocation not confirmed' }
Invoke-Adb @('shell', 'dumpsys', 'nfc') | Set-Content -LiteralPath (Join-Path $outputDirectory 'nfc-after.txt')
Invoke-Adb @('shell', 'cmd', 'role', 'get-role-holders', '--user', '0', 'android.app.role.WALLET') |
    Set-Content -LiteralPath (Join-Path $outputDirectory 'wallet-role-after.txt')
Invoke-Adb @('shell', 'settings', 'get', 'secure', 'nfc_payment_default_component') |
    Set-Content -LiteralPath (Join-Path $outputDirectory 'payment-component-after.txt')
Invoke-Adb @('uninstall', 'dev.pixelcard.uidlab.test')
Write-Output 'Read-only diagnostic stages completed; temporary privilege revoked and verified.'
