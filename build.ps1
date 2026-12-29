# Usage: .\build.ps1 testDebugUnitTest lintDebug assembleRelease
$env:JAVA_HOME = "$HOME\Android\jdk-21"
$env:ANDROID_HOME = "$HOME\Android\Sdk"
# Gradle's test worker breaks on stray quotes in PATH.
$env:PATH = "$env:JAVA_HOME\bin;" + $env:PATH.Replace('"', '')
Push-Location $PSScriptRoot
try { & .\gradlew.bat --console=plain @args; $code = $LASTEXITCODE } finally { Pop-Location }
exit $code