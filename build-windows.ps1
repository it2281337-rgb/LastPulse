# Use the JDK on PATH without changing the user's JAVA_HOME.
$ErrorActionPreference = 'Stop'
$previousHome = $env:JAVA_HOME
Push-Location $PSScriptRoot
try {
    $java = (Get-Command java.exe).Source
    $settings = & $java -XshowSettings:properties -version 2>&1 | Out-String
    if ($settings -notmatch '(?m)^\s*java.specification.version = 21\s*$') {
        throw 'Add JDK 21 to PATH before running this script.'
    }
    if ($settings -notmatch '(?m)^\s*java.home = (.+)$') { throw 'Cannot locate JDK 21.' }
    $env:JAVA_HOME = $Matches[1].Trim()
    # Java on Windows reads Gradle worker argument files in the native code page.
    if ($settings -notmatch '(?m)^\s*native.encoding = (\S+)') { throw 'Unknown native encoding.' }
    & .\gradlew.bat "-Dfile.encoding=$($Matches[1])" test build @args
    if ($LASTEXITCODE) { throw "Gradle failed ($LASTEXITCODE)" }
} finally {
    $env:JAVA_HOME = $previousHome
    Pop-Location
}
