# resume-cli 快速运行脚本（UTF-8 BOM，兼容 Windows PowerShell）
# 用法:
#   .\run.ps1                 # 中文交互菜单
#   .\run.ps1 mock            # 非交互 Mock 全流程
#   .\run.ps1 parse|extract|score|help|build|test|desktop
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
    Write-Host "[*] 已加载本地 .env（仅当前进程）" -ForegroundColor DarkGray
}

Load-DotEnv

function Ensure-Utf8 {
    try {
        chcp 65001 | Out-Null
        [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
        $OutputEncoding = New-Object System.Text.UTF8Encoding $false
    } catch {
        # ignore
    }
}

function Ensure-Jar {
    if (-not (Test-Path -LiteralPath $Jar)) {
        Write-Host "[*] 未找到程序包，正在自动打包..." -ForegroundColor Cyan
        & mvn -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "Maven 打包失败"
        }
    }
}

function Invoke-Cli {
    param([Parameter(Mandatory = $true)][string[]]$CliArgs)
    Ensure-Utf8
    Ensure-Jar
    Write-Host ("[>] 执行: java -jar resume-cli.jar " + ($CliArgs -join " ")) -ForegroundColor DarkGray
    & java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -jar $Jar @CliArgs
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
    return ($ans -match '^[Yy是]')
}

function Show-Menu {
    Write-Host ""
    Write-Host "======== AI 简历解析工具 ========" -ForegroundColor Green
    Write-Host "  1) 全流程（选简历：解析+抽取+打分）"
    Write-Host "  2) Mock 解析样例 PDF"
    Write-Host "  3) Mock 结构化抽取 -> examples/result.json"
    Write-Host "  4) Mock JD 匹配打分 -> examples/score.json"
    Write-Host "  5) 解析 PDF（浏览选择）"
    Write-Host "  6) 结构化抽取（浏览选择）"
    Write-Host "  7) JD 匹配打分（浏览选择）"
    Write-Host "  8) 查看 examples 目录下的 PDF"
    Write-Host "  9) 查看命令帮助"
    Write-Host "  d) 打开桌面版界面"
    Write-Host "  b) 重新打包项目"
    Write-Host "  0) 退出"
    Write-Host "================================"
    return (Read-Host "请选择")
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
        Write-Host "  （未找到 PDF 文件）" -ForegroundColor Yellow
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

    Show-PdfList -Files $files -Title ("当前目录 PDF 列表：{0}" -f (Resolve-Path -LiteralPath $scanDir))

    Write-Host ""
    Write-Host "  [D] 扫描其他文件夹" -ForegroundColor DarkGray
    Write-Host "  [P] 手动输入/粘贴完整路径" -ForegroundColor DarkGray
    $sel = Read-Host "请输入 PDF 编号（或 D / P）"

    if ($sel -match '^[Dd]$') {
        $customDir = Read-Host "请输入文件夹路径"
        $customDir = $customDir.Trim().Trim('"')
        if (-not (Test-Path -LiteralPath $customDir)) {
            throw "文件夹不存在: $customDir"
        }
        $scanDir = $customDir
        $files = Get-PdfFiles -Dir $scanDir
        Show-PdfList -Files $files -Title ("当前目录 PDF 列表：{0}" -f $scanDir)
        if ($files.Count -eq 0) {
            throw "该文件夹下没有 PDF"
        }
        $sel = Read-Host "请输入 PDF 编号"
    }

    if ($sel -match '^[Pp]$') {
        $p = Read-Host "请输入 PDF 完整路径"
        $p = $p.Trim().Trim('"')
        if ([string]::IsNullOrWhiteSpace($p) -or -not (Test-Path -LiteralPath $p)) {
            throw "文件不存在: $p"
        }
        return $p
    }

    if ($sel -match '^\d+$') {
        $idx = [int]$sel - 1
        if ($idx -lt 0 -or $idx -ge $files.Count) {
            throw "编号无效"
        }
        return $files[$idx].FullName
    }

    throw "无效选择: $sel"
}

function Invoke-MockDemo {
    Write-Host ""
    Write-Host "===== Mock 演示：解析 + 抽取 + 打分 =====" -ForegroundColor Cyan
    Write-Host "[1/3] 正在解析样例简历..." -ForegroundColor Yellow
    [void](Invoke-Cli -CliArgs @("parse", $SamplePdf, "--mock"))

    Write-Host ""
    Write-Host "[2/3] 正在结构化抽取 -> examples/result.json ..." -ForegroundColor Yellow
    [void](Invoke-Cli -CliArgs @("extract", $SamplePdf, "--mock", "--output", ".\examples\result.json"))
    Write-Host "    已保存: examples\result.json" -ForegroundColor Green

    Write-Host ""
    Write-Host "[3/3] 正在 JD 匹配打分 -> examples/score.json ..." -ForegroundColor Yellow
    [void](Invoke-Cli -CliArgs @("score", $SamplePdf, "--jd", $JdFile, "--mock", "--output", ".\examples\score.json"))
    Write-Host "    已保存: examples\score.json" -ForegroundColor Green

    Write-Host ""
    Write-Host "全部完成。可用记事本打开结果文件查看。" -ForegroundColor Green
    Write-Host "  notepad .\examples\result.json" -ForegroundColor DarkGray
    Write-Host "  notepad .\examples\score.json" -ForegroundColor DarkGray
}

function Run-Action {
    param([string]$Choice)

    switch ($Choice) {
        "0" { return "exit" }
        "1" {
            $pdf = Resolve-PdfPath
            Write-Host ("已选择: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "是否使用 Mock 离线模式？（选 N 将调用真实 AI）" $true
            $jd = Read-Host "JD 文本路径（直接回车默认 .\examples\jd.txt）"
            if ([string]::IsNullOrWhiteSpace($jd)) { $jd = $JdFile }
            $jd = $jd.Trim().Trim('"')

            Write-Host ""
            Write-Host "===== 1/3 解析 =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("parse", $pdf, "--mock"))
            } else {
                [void](Invoke-Cli -CliArgs @("parse", $pdf))
            }

            Write-Host ""
            Write-Host "===== 2/3 抽取 =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--mock", "--output", ".\examples\result.json"))
            } else {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--output", ".\examples\result.json"))
            }

            Write-Host ""
            Write-Host "===== 3/3 打分 =====" -ForegroundColor Cyan
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--mock", "--output", ".\examples\score.json"))
            } else {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--output", ".\examples\score.json"))
            }

            Write-Host ""
            Write-Host "完成。结果：examples\result.json 、 examples\score.json" -ForegroundColor Green
            return "ok"
        }
        "2" {
            Write-Host "正在 Mock 解析样例 PDF..." -ForegroundColor Yellow
            [void](Invoke-Cli -CliArgs @("parse", $SamplePdf, "--mock"))
            return "ok"
        }
        "3" {
            Write-Host "正在 Mock 结构化抽取..." -ForegroundColor Yellow
            [void](Invoke-Cli -CliArgs @("extract", $SamplePdf, "--mock", "--output", ".\examples\result.json"))
            Write-Host "已保存: examples\result.json" -ForegroundColor Green
            return "ok"
        }
        "4" {
            Write-Host "正在 Mock JD 匹配打分..." -ForegroundColor Yellow
            [void](Invoke-Cli -CliArgs @("score", $SamplePdf, "--jd", $JdFile, "--mock", "--output", ".\examples\score.json"))
            Write-Host "已保存: examples\score.json" -ForegroundColor Green
            return "ok"
        }
        "5" {
            $pdf = Resolve-PdfPath
            Write-Host ("已选择: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "是否使用 Mock 离线模式？（选 N 将调用真实 AI）" $true
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("parse", $pdf, "--mock"))
            } else {
                [void](Invoke-Cli -CliArgs @("parse", $pdf))
            }
            return "ok"
        }
        "6" {
            $pdf = Resolve-PdfPath
            Write-Host ("已选择: " + $pdf) -ForegroundColor Green
            $useMock = Ask-YesNo "是否使用 Mock 离线模式？（选 N 将调用真实 AI）" $true
            $out = ".\examples\result.json"
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--mock", "--output", $out))
            } else {
                [void](Invoke-Cli -CliArgs @("extract", $pdf, "--output", $out))
            }
            Write-Host "已保存: $out" -ForegroundColor Green
            return "ok"
        }
        "7" {
            $pdf = Resolve-PdfPath
            Write-Host ("已选择: " + $pdf) -ForegroundColor Green
            $jd = Read-Host "JD 文本路径（直接回车默认 .\examples\jd.txt）"
            if ([string]::IsNullOrWhiteSpace($jd)) { $jd = $JdFile }
            $jd = $jd.Trim().Trim('"')
            $useMock = Ask-YesNo "是否使用 Mock 离线模式？（选 N 将调用真实 AI）" $true
            $out = ".\examples\score.json"
            if ($useMock) {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--mock", "--output", $out))
            } else {
                [void](Invoke-Cli -CliArgs @("score", $pdf, "--jd", $jd, "--output", $out))
            }
            Write-Host "已保存: $out" -ForegroundColor Green
            return "ok"
        }
        "8" {
            $files = Get-PdfFiles -Dir ".\examples"
            Show-PdfList -Files $files -Title "examples 目录下的 PDF："
            return "ok"
        }
        "9" {
            Write-Host "正在显示帮助..." -ForegroundColor Yellow
            [void](Invoke-Cli -CliArgs @("--help"))
            return "ok"
        }
        { $_ -in @("d", "D") } {
            Write-Host "正在启动桌面版界面..." -ForegroundColor Cyan
            Ensure-Jar
            & java "-Dfile.encoding=UTF-8" "-Dloader.main=com.resume.cli.desktop.ResumeDesktopMain" -jar $Jar
            return "ok"
        }
        { $_ -in @("b", "B") } {
            Write-Host "正在打包..." -ForegroundColor Cyan
            & mvn -DskipTests package | Out-Host
            Write-Host "打包完成。" -ForegroundColor Green
            return "ok"
        }
        default {
            Write-Host "无效选项，请重新选择。" -ForegroundColor Yellow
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
            Write-Host "正在启动桌面版..." -ForegroundColor Cyan
            Ensure-Jar
            & java "-Dfile.encoding=UTF-8" "-Dloader.main=com.resume.cli.desktop.ResumeDesktopMain" -jar $Jar
            exit $LASTEXITCODE
        }
        { $_ -in @("--", "raw", "run") } {
            if (($null -eq $Rest) -or ($Rest.Count -eq 0)) {
                Write-Host "用法: .\run.ps1 raw parse .\examples\sample.pdf --mock" -ForegroundColor Yellow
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
            Write-Host "已退出。" -ForegroundColor Green
            exit 0
        }
    } catch {
        Write-Host ("[错误] " + $_.Exception.Message) -ForegroundColor Red
    }
    Write-Host ""
    Write-Host "按回车返回菜单..." -ForegroundColor DarkGray
    [void](Read-Host)
}