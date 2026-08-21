# resume-cli quick runner (UTF-8 with BOM)
# Usage:
#   .\run.ps1                 # interactive menu
#   .\run.ps1 mock            # non-interactive mock demo
#   .\run.ps1 parse|extract|score|help|build|test
#   .\run.ps1 raw parse .\examples\sample.pdf --mock

param(
    [Parameter(Position = 0)]
    [string]$Action = "menu",

    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$Rest
)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

$Jar = Join-Path $PSScriptRoot "target\resume-cli.jar"
$SamplePdf = ".\examples\sample.pdf"
$JdFile = ".\examples\jd.txt"
$script:LastCliExitCode = 0

function Load-DotEnv {
    $envFile = Join-Path $PSScriptRoot ".env"
    if (-not (Test-Path -LiteralPath $envFile)) {
        return
    }
    Get-Content -LiteralPath $envFile -Encoding UTF8 | ForEach-Object {
        $line = $_.Trim()
        if ($line -eq "" -or $line.StartsWith("#")) { return }
        $eq = $line.IndexOf("=")
        if ($eq -lt 1) { return }
        $name = $line.Substring(0, $eq).Trim()
        $value = $line.Substring($eq + 1).Trim().Trim('"').Trim("'")
        if ($name -match "^[A-Za-z_][A-Za-z0-9_]*$") {
            [Environment]::SetEnvironmentVariable($name, $value, "Process")
            Set-Item -Path ("Env:" + $name) -Value $value
        }
    }
    Write-Host "[*] Loaded local .env (process only)" -ForegroundColor DarkGray
}

Load-DotEnv

function Ensure-Utf8 {
    try {
        chcp 65001 | Out-Null
        [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
    } catch {
        # ignore
    }
}

function Ensure-Jar {
    if (-not (Test-Path -LiteralPath $Jar)) {
        Write-Host "[*] JAR missing, packaging..." -ForegroundColor Cyan
        & mvn -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "Maven package failed"
        }
    }
}

function Invoke-Cli {
    param([Parameter(Mandatory = $true)][string[]]$CliArgs)
    Ensure-Utf8
    Ensure-Jar
    Write-Host ("[>] java -jar resume-cli.jar " + ($CliArgs -join " ")) -ForegroundColor DarkGray
    & java "-Dfile.encoding=UTF-8" -jar $Jar @CliArgs
    $script:LastCliExitCode = $LASTEXITCODE
    if ($null -eq $script:LastCliExitCode) {
        $script:LastCliExitCode = 0
    }
    return $script:LastCliExitCode
}

function Ask-YesNo {
    param([string]$Question, [bool]$DefaultYes = $true)
    $hint = if ($DefaultYes) { "Y/n" } else { "y/N" }
    $ans = Read-Host ("{0} ({1})" -f $Question, $hint)
    if ([string]::IsNullOrWhiteSpace($ans)) {
        return $DefaultYes
    }
    return ($ans -match '^[Yy]')
}

function Show-Menu {
    Write-Host ""
    Write-Host "======== AI Resume CLI / AI 简历解析 ========" -ForegroundColor Green
    Write-Host "  1) Full pipeline (pick PDF: parse+extract+score)"
    Write-Host "  2) Mock parse sample PDF"
    Write-Host "  3) Mock extract -> examples/result.json"
    Write-Host "  4) Mock score   -> examples/score.json"
    Write-Host "  5) Parse PDF (browse)"
    Write-Host "  6) Extract PDF (browse)"
    Write-Host "  7) Score PDF (browse)"
    Write-Host "  8) List PDFs in examples/"
    Write-Host "  9) Show --help"
    Write-Host "  d) Open Desktop UI"
    Write-Host "  b) Rebuild jar"
    Write-Host "  0) Exit"
    Write-Host "============================================"
    return (Read-Host "Select")
}

function Get-PdfFiles {
    param(
        [string]$Dir = ".\examples",
        [switch]$Recurse
    )
    if (-not (Test-Path -LiteralPath $Dir)) {
        return @()
    }
    $params = @{
        Path = $Dir
        Filter = "*.pdf"
        File = $true
        ErrorAction = "SilentlyContinue"
    }
    if ($Recurse) { $params.Recurse = $true }
    return @(Get-ChildItem @params | Sort-Object Name)
}

function Show-PdfList {
    param([System.IO.FileInfo[]]$Files, [string]$Title)
    Write-Host ""
    Write-Host $Title -ForegroundColor Cyan
    if ($null -eq $Files -or $Files.Count -eq 0) {
        Write-Host "  (no PDF found)" -ForegroundColor Yellow
        return
    }
    for ($i = 0; $i -lt $Files.Count; $i++) {
        $f = $Files[$i]
        $sizeKb = [math]::Round($f.Length / 1KB, 1)
        Write-Host ("  [{0}] {1}  ({2} KB)" -f ($i + 1), $f.Name, $sizeKb)
    }
}

function Resolve-PdfPath {
    $scanDir = ".\examples"
    $files = Get-PdfFiles -Dir $scanDir

    Show-PdfList -Files $files -Title ("PDF list: {0}" -f (Resolve-Path -LiteralPath $scanDir))

    Write-Host ""
    Write-Host "  [D] Scan another folder" -ForegroundColor DarkGray
    Write-Host "  [P] Paste full path" -ForegroundColor DarkGray
    $sel = Read-Host "Enter PDF number (or D / P)"

    if ($sel -match '^[Dd]$') {
        $customDir = Read-Host "Folder path"
        $customDir = $customDir.Trim().Trim('"')
        if (-not (Test-Path -LiteralPath $customDir)) {
            throw "Folder not found: $customDir"
        }
        $scanDir = $customDir
        $files = Get-PdfFiles -Dir $scanDir
        Show-PdfList -Files $files -Title ("PDF list: {0}" -f $scanDir)
        if ($files.Count -eq 0) {
            throw "No PDF in folder"
        }
        $sel = Read-Host "Enter PDF number"
    }

    if ($sel -match '^[Pp]$') {
        $p = Read-Host "Full PDF path"
        $p = $p.Trim().Trim('"')
        if ([string]::IsNullOrWhiteSpace($p) -or -not (Test-Path -LiteralPath $p)) {
            throw "File not found: $p"
        }
        return $p
    }

    if ($sel -match '^\d+$') {
        $idx = [int]$sel - 1
        if ($idx -lt 0 -or $idx -ge $files.Count) {
            throw "Invalid number"
        }
        return $files[$idx].FullName
    }

    throw "Invalid choice: $sel"
}

function Invoke-MockDemo {
    Write-Host "`n===== Mock demo: parse + extract + score =====" -ForegroundColor Cyan
    [void](Invoke-Cli -CliArgs @("parse", $SamplePdf, "--mock"))
    Write-Host "`n----- extract -----" -ForegroundColor Cyan
    [void](Invoke-Cli -CliArgs @("extract", $SamplePdf, "--mock", "--output", ".\examples\result.json"))
    Write-Host "`n----- score -----" -ForegroundColor Cyan
    [void](Invoke-Cli -CliArgs @("score", $SamplePdf, "--jd", $JdFile, "--mock", "--output", ".\examples\score.json"))
    Write-Host "`nDone. Saved: examples\result.json , examples\score.json" -ForegroundColor Green
}

function Run-Action {
    param([string]$Choice)

    switch ($Choice) {
        "0" { return "exit" }
        "1" {
            $pdf = Resolve-PdfPath
            Write-Host ("Selected: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "Use Mock mode? (N = real AI)" $true
            $jd = Read-Host "JD path (Enter = .\examples\jd.txt)"
            if ([string]::IsNullOrWhiteSpace($jd)) { $jd = $JdFile }
            $jd = $jd.Trim().Trim('"')

            Write-Host "`n===== 1/3 parse =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("parse", $pdf, "--mock"))
            } else {
                [void](Invoke-Cli -CliArgs @("parse", $pdf))
            }

            Write-Host "`n===== 2/3 extract =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--mock", "--output", ".\examples\result.json"))
            } else {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--output", ".\examples\result.json"))
            }

            Write-Host "`n===== 3/3 score =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--mock", "--output", ".\examples\score.json"))
            } else {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--output", ".\examples\score.json"))
            }

            Write-Host "`nDone: examples\result.json , examples\score.json" -ForegroundColor Green
            return "ok"
        }
        "2" {
            [void](Invoke-Cli -CliArgs @("parse", $SamplePdf, "--mock"))
            return "ok"
        }
        "3" {
            [void](Invoke-Cli -CliArgs @("extract", $SamplePdf, "--mock", "--output", ".\examples\result.json"))
            Write-Host "Saved: examples\result.json" -ForegroundColor Green
            return "ok"
        }
        "4" {
            [void](Invoke-Cli -CliArgs @("score", $SamplePdf, "--jd", $JdFile, "--mock", "--output", ".\examples\score.json"))
            Write-Host "Saved: examples\score.json" -ForegroundColor Green
            return "ok"
        }
        "5" {
            $pdf = Resolve-PdfPath
            Write-Host ("Selected: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "Use Mock mode? (N = real AI)" $true
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("parse", $pdf, "--mock"))
            } else {
                [void](Invoke-Cli -CliArgs @("parse", $pdf))
            }
            return "ok"
        }
        "6" {
            $pdf = Resolve-PdfPath
            Write-Host ("Selected: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "Use Mock mode? (N = real AI)" $true
            $out = ".\examples\result.json"
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--mock", "--output", $out))
            } else {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--output", $out))
            }
            Write-Host "Saved: $out" -ForegroundColor Green
            return "ok"
        }
        "7" {
            $pdf = Resolve-PdfPath
            Write-Host ("Selected: " + $pdf) -ForegroundColor Green
            $jd = Read-Host "JD path (Enter = .\examples\jd.txt)"
            if ([string]::IsNullOrWhiteSpace($jd)) { $jd = $JdFile }
            $jd = $jd.Trim().Trim('"')
            $useMock = Ask-YesNo "Use Mock mode? (N = real AI)" $true
            $out = ".\examples\score.json"
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--mock", "--output", $out))
            } else {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--output", $out))
            }
            Write-Host "Saved: $out" -ForegroundColor Green
            return "ok"
        }
        "8" {
            $files = Get-PdfFiles -Dir ".\examples"
            Show-PdfList -Files $files -Title "PDFs in examples/:"
            return "ok"
        }
        "9" {
            [void](Invoke-Cli -CliArgs @("--help"))
            return "ok"
        }
        { $_ -in @("d", "D") } {
            Write-Host "Starting Desktop UI..." -ForegroundColor Cyan
            Ensure-Jar
            & java "-Dfile.encoding=UTF-8" "-Dloader.main=com.resume.cli.desktop.ResumeDesktopMain" -jar $Jar
            return "ok"
        }
        { $_ -in @("b", "B") } {
            Write-Host "Packaging..." -ForegroundColor Cyan
            & mvn -DskipTests package | Out-Host
            return "ok"
        }
        default {
            Write-Host "Invalid option" -ForegroundColor Yellow
            return "ok"
        }
    }
}

Ensure-Utf8

if ($Action -ne "menu") {
    $cmd = $Action.ToLowerInvariant()
    switch ($cmd) {
        "exit" { exit 0 }
        "build" { & mvn -DskipTests package; exit $LASTEXITCODE }
        "test" { & mvn test; exit $LASTEXITCODE }
        "help" { exit (Invoke-Cli -CliArgs @("--help")) }
        "parse" { exit (Invoke-Cli -CliArgs @("parse", $SamplePdf, "--mock")) }
        "extract" { exit (Invoke-Cli -CliArgs @("extract", $SamplePdf, "--mock", "--output", ".\examples\result.json")) }
        "score" { exit (Invoke-Cli -CliArgs @("score", $SamplePdf, "--jd", $JdFile, "--mock", "--output", ".\examples\score.json")) }
        "mock" {
            Invoke-MockDemo
            exit $script:LastCliExitCode
        }
        "desktop" {
            Ensure-Jar
            & java "-Dfile.encoding=UTF-8" "-Dloader.main=com.resume.cli.desktop.ResumeDesktopMain" -jar $Jar
            exit $LASTEXITCODE
        }
        { $_ -in @("--", "raw", "run") } {
            if (($null -eq $Rest) -or ($Rest.Count -eq 0)) {
                Write-Host "Usage: .\run.ps1 raw parse .\examples\sample.pdf --mock" -ForegroundColor Yellow
                exit 2
            }
            exit (Invoke-Cli -CliArgs $Rest)
        }
        default {
            $all = @($Action) + @($Rest)
            exit (Invoke-Cli -CliArgs $all)
        }
    }
}

while ($true) {
    try {
        $choice = Show-Menu
        $result = Run-Action $choice
        if ($result -eq "exit") {
            Write-Host "Bye." -ForegroundColor Green
            exit 0
        }
    } catch {
        Write-Host ("[Error] " + $_.Exception.Message) -ForegroundColor Red
    }
    Write-Host ""
    Write-Host "Press Enter to return to menu..." -ForegroundColor DarkGray
    [void](Read-Host)
}