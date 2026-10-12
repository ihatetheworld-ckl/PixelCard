param([string]$JavaHome, [string]$ProxyHost, [int]$ProxyPort = 10808,
    [string]$RuntimeRoot = 'D:\RuntimeEnvironment',
    [string[]]$Tasks = @('assembleDebug', 'testDebugUnitTest', 'lintDebug', 'assembleDebugAndroidTest'))
$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path -Parent $PSScriptRoot
$previousJava = $env:JAVA_HOME
$previousOptions = $env:JAVA_TOOL_OPTIONS
$previousGradle = $env:GRADLE_USER_HOME
Push-Location $projectDirectory
try {
    $managedJava = Join-Path $RuntimeRoot 'Java\temurin-17.0.20.1'
    if ($JavaHome) { $env:JAVA_HOME = $JavaHome }
    elseif (Test-Path -LiteralPath (Join-Path $managedJava 'bin\java.exe')) { $env:JAVA_HOME = $managedJava }
    $managedCache = Join-Path $RuntimeRoot 'Gradle\cache'
    if (Test-Path -LiteralPath $managedCache) { $env:GRADLE_USER_HOME = $managedCache }
    # A short path avoids Windows AF_UNIX socket path limits in Gradle JVMs.
    $temporaryDirectory = if (Test-Path -LiteralPath $RuntimeRoot) {
        Join-Path $RuntimeRoot 'Temp'
    } else { Join-Path $projectDirectory '.tmp' }
    New-Item -ItemType Directory -Path $temporaryDirectory -Force | Out-Null
    $env:JAVA_TOOL_OPTIONS = "$previousOptions -Djdk.net.unixdomain.tmpdir=$temporaryDirectory"
    if ($ProxyHost) {
        if ($ProxyHost -notmatch '^[a-zA-Z0-9.-]+$') { throw 'Invalid proxy host' }
        $env:JAVA_TOOL_OPTIONS += " -Dhttps.proxyHost=$ProxyHost -Dhttps.proxyPort=$ProxyPort -Dhttp.proxyHost=$ProxyHost -Dhttp.proxyPort=$ProxyPort"
    }
    & .\gradlew.bat --no-daemon @Tasks
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed: $LASTEXITCODE" }
} finally {
    $env:JAVA_HOME = $previousJava
    $env:JAVA_TOOL_OPTIONS = $previousOptions
    $env:GRADLE_USER_HOME = $previousGradle
    Pop-Location
}
