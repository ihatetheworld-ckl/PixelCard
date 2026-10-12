param([string]$JavaHome, [string]$ProxyHost, [int]$ProxyPort = 10808)
$ErrorActionPreference = 'Stop'
$projectDirectory = Split-Path -Parent $PSScriptRoot
$previousJava = $env:JAVA_HOME
$previousOptions = $env:JAVA_TOOL_OPTIONS
$previousGradle = $env:GRADLE_USER_HOME
Push-Location $projectDirectory
try {
    if ($JavaHome) { $env:JAVA_HOME = $JavaHome }
    # Native Windows AF_UNIX requires a short temporary path. D:\CodexWorkspace\PixelCard is suitable.
    $temporaryDirectory = Join-Path $projectDirectory '.tmp'
    New-Item -ItemType Directory -Path $temporaryDirectory -Force | Out-Null
    $env:JAVA_TOOL_OPTIONS = "$previousOptions -Djdk.net.unixdomain.tmpdir=$temporaryDirectory"
    if ($ProxyHost) {
        if ($ProxyHost -notmatch '^[a-zA-Z0-9.-]+$') { throw 'Invalid proxy host' }
        $env:JAVA_TOOL_OPTIONS += " -Dhttps.proxyHost=$ProxyHost -Dhttps.proxyPort=$ProxyPort -Dhttp.proxyHost=$ProxyHost -Dhttp.proxyPort=$ProxyPort"
    }
    & .\gradlew.bat --no-daemon assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed: $LASTEXITCODE" }
} finally {
    $env:JAVA_HOME = $previousJava
    $env:JAVA_TOOL_OPTIONS = $previousOptions
    $env:GRADLE_USER_HOME = $previousGradle
    Pop-Location
}
