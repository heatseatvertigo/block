param(
    [switch]$Release
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$gradlew = Join-Path $root "gradlew.bat"
$task = if ($Release) { "assembleRelease" } else { "assembleDebug" }

if (Test-Path $gradlew) {
    & $gradlew $task
} elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
    gradle $task
} else {
    throw "Gradle nao encontrado. Abra o projeto no Android Studio primeiro, ou instale o Android Studio/Gradle."
}

$variant = if ($Release) { "release" } else { "debug" }
$apk = Join-Path $root "app\build\outputs\apk\$variant\app-$variant.apk"
$outDir = Join-Path $root "dist"
$outApk = Join-Path $outDir "FocusBlock-$variant.apk"

if (!(Test-Path $apk)) {
    throw "APK nao encontrado em $apk"
}

New-Item -ItemType Directory -Force -Path $outDir | Out-Null
Copy-Item -Force $apk $outApk

Write-Host "APK pronto: $outApk"
