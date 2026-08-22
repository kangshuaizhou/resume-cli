# resume-cli 录屏演示（离线快跑）
#   .\正式演示.bat  或  .\demo.bat
#   .\demo-record.ps1 -Fast -SkipOpen -SkipDesktop

param(
    [string]$Pdf = "",
    [string]$Jd = ".\examples\jd.txt",
    [string]$Jd2 = ".\examples\jd-backend.txt",
    [int]$PauseSeconds = 5,
    [switch]$Fast,
    [switch]$SkipOpen,
    [switch]$SkipDesktop,
    [switch]$SkipBuild,
    [string]$Name = "康帅洲",
    [string]$Contact = "手机 / 微信：18011989637"
)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
if ($Fast) { $PauseSeconds = 2 }

if ([string]::IsNullOrWhiteSpace($Pdf)) {
    $candidates = @(
        (Join-Path $PSScriptRoot "examples\kang-resume.pdf"),
        "c:\Users\kang\Desktop\康帅洲-18011989637.pdf"
    )
    foreach ($c in $candidates) { if (Test-Path -LiteralPath $c) { $Pdf = $c; break } }
}

$Jar = Join-Path $PSScriptRoot "target\resume-cli.jar"
$Out = Join-Path $PSScriptRoot "examples"
$ParseTxt = Join-Path $Out "parse.txt"
$ResultJson = Join-Path $Out "result.json"
$ScoreJson = Join-Path $Out "score.json"
$ScoreHtml = Join-Path $Out "score.html"
$CompareHtml = Join-Path $Out "compare.html"
$RankHtml = Join-Path $Out "rank.html"
$AnonJson = Join-Path $Out "anon.json"
$EmptyJd = Join-Path $Out "empty-jd.txt"
$script:StepNo = 0
$script:LastCliExit = 0
$mockArgs = @("--mock")

function Ensure-Utf8 {
    try { chcp 65001 | Out-Null } catch {}
}

function Enable-VtColor {
    try {
        $sig = @"
[DllImport("kernel32.dll")] public static extern IntPtr GetStdHandle(int n);
[DllImport("kernel32.dll")] public static extern bool GetConsoleMode(IntPtr h, out uint m);
[DllImport("kernel32.dll")] public static extern bool SetConsoleMode(IntPtr h, uint m);
"@
        $t = Add-Type -MemberDefinition $sig -Name "Vt$([guid]::NewGuid().ToString('N').Substring(0,6))" -PassThru
        $h = $t::GetStdHandle(-11); $m = [uint32]0
        if ($t::GetConsoleMode($h, [ref]$m)) { [void]$t::SetConsoleMode($h, ($m -bor 4)) }
    } catch {}
}

function Write-Section {
    param([string]$Title)
    $script:StepNo++
    Write-Host ""
    Write-Host ("=" * 70) -ForegroundColor Cyan
    Write-Host ("  {0}. {1}" -f $script:StepNo, $Title) -ForegroundColor Cyan
    Write-Host ("=" * 70) -ForegroundColor Cyan
}

function Write-Explain {
    param([string[]]$Lines)
    Write-Host ""
    Write-Host "  【讲述】" -ForegroundColor Magenta
    foreach ($line in $Lines) { Write-Host ("  ▎ {0}" -f $line) -ForegroundColor Yellow }
}

function Wait-Read {
    param([int]$Seconds = $PauseSeconds, [string]$Hint = "")
    if ($Seconds -le 0) { return }
    Write-Host ("  ---- {0}（{1}s）----" -f $Hint, $Seconds) -ForegroundColor DarkGray
    Start-Sleep -Seconds $Seconds
}

function Ensure-Jar {
    if ($SkipBuild -and (Test-Path -LiteralPath $Jar)) { return }
    if (-not (Test-Path -LiteralPath $Jar)) {
        Write-Host "  正在打包..." -ForegroundColor Yellow
        & mvn -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw "打包失败" }
    }
}

function Invoke-Cli {
    param([string[]]$CliArgs, [switch]$ExpectError)
    Write-Host ""
    Write-Host ("  > java -jar target\resume-cli.jar {0}" -f ($CliArgs -join " ")) -ForegroundColor Green
    $argLine = ($CliArgs | ForEach-Object {
        if ($_ -match '[\s"]') { '"' + ($_ -replace '"', '\"') + '"' } else { $_ }
    }) -join " "
    $cmd = "set RESUME_CLI_QUIET=1&& java -Dresume.cli.quiet=true -Dlogging.level.com.resume.cli=WARN -Dlogging.level.com.resume.cli.trace=WARN -Dfile.encoding=UTF-8 -jar `"$Jar`" $argLine"
    cmd /c $cmd
    $script:LastCliExit = $LASTEXITCODE
    if ($ExpectError -and $script:LastCliExit -ne 0) {
        Write-Host "  ✓ 预期错误已触发" -ForegroundColor Red
    } elseif (-not $ExpectError -and $script:LastCliExit -ne 0) {
        throw "命令失败: $($CliArgs -join ' ')"
    }
}

# ========== main ==========
Ensure-Utf8; Enable-VtColor; Ensure-Jar
if (-not $Pdf -or -not (Test-Path -LiteralPath $Pdf)) { throw "未找到简历 PDF" }
if (-not (Test-Path -LiteralPath $Jd)) { throw "未找到 JD" }
if (-not (Test-Path -LiteralPath $Jd2)) { throw "未找到第二份 JD: $Jd2" }

Clear-Host
Write-Host ""
Write-Host "  resume-cli 演示录屏（离线）" -ForegroundColor Green
Write-Host ("  候选人: {0}  |  {1}" -f $Name, $Contact)
Write-Host ("  简历: {0}" -f $Pdf)
Wait-Read -Seconds 3 -Hint "开始"

# 1 安装与运行
Write-Section "安装与运行方式"
Write-Explain @(
    "依赖 JDK 17 + Maven，打包产物 target\resume-cli.jar。",
    "演示使用 --mock 离线模式，面试官零配置可复现。",
    "真实 Key 放 .env，不进仓库。"
)
Wait-Read -Hint "阅读"
Write-Host "  > java -version" -ForegroundColor Green
cmd /c "java -version"
Write-Host ("  > jar: {0} ({1:N0} bytes)" -f (Get-Item $Jar).Name, (Get-Item $Jar).Length)
Invoke-Cli -CliArgs @("--help")
Wait-Read -Hint "查看帮助"

# 2 parse
Write-Section "parse 命令演示"
Write-Explain @(
    "读取 PDF 提取文本；支持异常：文件不存在、非 PDF、损坏、空文本。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("parse", $Pdf) + $mockArgs + @("-o", $ParseTxt))
if (Test-Path $ParseTxt) {
    Get-Content $ParseTxt -Encoding UTF8 -TotalCount 10 | ForEach-Object { Write-Host ("    $_") }
}
Wait-Read -Hint "查看解析结果"

Write-Explain @("错误演示 ① 文件不存在 → FILE_NOT_EXIST")
Wait-Read -Seconds 2 -Hint "错误演示"
Invoke-Cli -CliArgs (@("parse", ".\examples\nope.pdf") + $mockArgs) -ExpectError

Write-Explain @("错误演示 ② 不是 PDF → INVALID_PDF")
Wait-Read -Seconds 2 -Hint "错误演示"
Invoke-Cli -CliArgs (@("parse", $Jd) + $mockArgs) -ExpectError
Wait-Read -Seconds 4 -Hint "看清红色错误框"

# 3 extract
Write-Section "extract 命令演示"
Write-Explain @(
    "调用 AI 抽取结构化 JSON：姓名/电话/教育/技能/经历等。",
    "非法 JSON 自动修复重试，字段做 Schema 校验。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("extract", $Pdf) + $mockArgs + @("-o", $ResultJson))
if (Test-Path $ResultJson) {
    Get-Content $ResultJson -Encoding UTF8 -TotalCount 25 | ForEach-Object { Write-Host ("    $_") }
}
Wait-Read -Seconds ([Math]::Max(4, $PauseSeconds)) -Hint "查看 JSON"

# 4 score
Write-Section "score 命令演示"
Write-Explain @(
    "输入简历 + JD，输出 0~100 分、维度分、评语、面试题。",
    "本地启发式 + 模型混合，输出命中/缺失技能与证据链。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("score", $Pdf, "--jd", $Jd) + $mockArgs + @("-o", $ScoreJson))
Wait-Read -Seconds ([Math]::Max(5, $PauseSeconds + 1)) -Hint "查看彩色评分看板"

Write-Explain @("错误演示 ③ JD 文件为空 → FILE_EMPTY")
"" | Set-Content -LiteralPath $EmptyJd -Encoding UTF8
Wait-Read -Seconds 2 -Hint "错误演示"
Invoke-Cli -CliArgs (@("score", $Pdf, "--jd", $EmptyJd) + $mockArgs) -ExpectError
Wait-Read -Seconds 3 -Hint "看清错误"

Invoke-Cli -CliArgs (@("score", $Pdf, "--jd", $Jd) + $mockArgs + @("-f", "html", "-o", $ScoreHtml))
if (-not $SkipOpen -and (Test-Path $ScoreHtml)) { Start-Process $ScoreHtml }
Wait-Read -Seconds 3 -Hint "HTML 报告"

# 5 项目结构
Write-Section "项目结构说明"
Write-Explain @(
    "command — Picocli 命令入口",
    "service — PDF 解析、抽取、混合打分、缓存",
    "prompt  — 提示词管理",
    "dto     — JSON Schema 模型",
    "exception — 业务错误码，终端友好输出",
    "test    — 单测 + WireMock 契约测试"
)
Wait-Read -Hint "阅读"
@(
    "src\main\java\com\resume\cli\command",
    "src\main\java\com\resume\cli\service",
    "src\main\java\com\resume\cli\prompt",
    "src\main\java\com\resume\cli\dto",
    "src\main\java\com\resume\cli\exception",
    "src\test\java"
) | ForEach-Object {
    $ok = if (Test-Path (Join-Path $PSScriptRoot $_)) { "OK" } else { "--" }
    Write-Host ("    [{0}] {1}" -f $ok, $_)
}

# 6 compare 雷达图
Write-Section "compare：多 JD 雷达对比（加分）"
Write-Explain @(
    "同一份简历对照多个岗位 JD，生成 SVG 雷达图。",
    "本演示：通用岗位 vs 后端岗位，直观看匹配差异。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("compare", $Pdf, "--jd", $Jd, "--jd", $Jd2) + $mockArgs + @("-f", "html", "-o", $CompareHtml))
if (-not $SkipOpen -and (Test-Path $CompareHtml)) { Start-Process $CompareHtml }
Wait-Read -Seconds ([Math]::Max(5, $PauseSeconds)) -Hint "查看雷达图"

# 7 rank 批量排名
Write-Section "rank：批量排名（加分）"
Write-Explain @(
    "多份简历对同一 JD 批量评分，输出排行榜 HTML。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("rank", $Pdf, "--jd", $Jd) + $mockArgs + @("-f", "html", "-o", $RankHtml))
if (-not $SkipOpen -and (Test-Path $RankHtml)) { Start-Process $RankHtml }
Wait-Read -Seconds 4 -Hint "查看排名"

# 8 anonymize 脱敏
Write-Section "anonymize：去标识化（加分）"
Write-Explain @(
    "导出前去除姓名、电话、邮箱等敏感信息，便于合规共享。"
)
Wait-Read -Hint "阅读"
Invoke-Cli -CliArgs (@("anonymize", $Pdf) + $mockArgs + @("-o", $AnonJson))
if (Test-Path $AnonJson) {
    Get-Content $AnonJson -Encoding UTF8 -TotalCount 15 | ForEach-Object { Write-Host ("    $_") }
}
Wait-Read -Seconds 3 -Hint "查看脱敏结果"

# 9 stats 指标
Write-Section "stats：运行指标（加分）"
Write-Explain @(
    "汇总本地评分次数、缓存命中等可观测指标。"
)
Wait-Read -Seconds 2 -Hint "阅读"
Invoke-Cli -CliArgs @("stats")
Wait-Read -Seconds 3 -Hint "查看指标"

# 10 Desktop（可选）
Write-Section "Desktop 桌面端（加分）"
Write-Explain @(
    "Swing 薄壳，复用同一套业务引擎；可视化选文件、评分、对比。"
)
Wait-Read -Hint "阅读"
if (-not $SkipDesktop) {
    Write-Host "  正在启动桌面端..." -ForegroundColor Yellow
    Start-Process -FilePath (Join-Path $PSScriptRoot "run-desktop.bat")
    Wait-Read -Seconds ([Math]::Max(8, $PauseSeconds + 3)) -Hint "可在桌面端点一次评分后关闭"
} else {
    Write-Host "  已跳过（彩排可用 -SkipDesktop）" -ForegroundColor DarkGray
    Wait-Read -Seconds 2
}

# 收尾
Write-Section "演示完成"
Write-Explain @(
    "必做：安装运行、parse、extract、score、项目结构 + 错误演示。",
    "加分：compare 雷达图、rank、anonymize、stats、Desktop。",
    ("提交人：{0}，联系方式：{1}" -f $Name, $Contact)
)
Wait-Read -Seconds 6 -Hint "可停止录屏"
Write-Host ""
Write-Host "  演示结束。" -ForegroundColor Green
exit 0
