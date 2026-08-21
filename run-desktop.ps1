# resume-cli Desktop launcher
$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
try { chcp 65001 | Out-Null } catch {}

$jar = Join-Path $PSScriptRoot "target\resume-cli.jar"
if (-not (Test-Path $jar)) {
    Write-Host "Packaging..." -ForegroundColor Cyan
    mvn -q -DskipTests package
}

Write-Host "Starting desktop UI..." -ForegroundColor Green
java "-Dfile.encoding=UTF-8" "-Dloader.main=com.resume.cli.desktop.ResumeDesktopMain" -jar $jar
