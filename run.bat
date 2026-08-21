@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

REM 快速入口：双击打开中文菜单；也可：run.bat mock
REM 强制控制台 UTF-8，避免中文提示乱码
set JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run.ps1" %*
set ERR=%ERRORLEVEL%

echo.
echo ----------------------------------------
if %ERR% neq 0 (
  echo 运行结束，退出码: %ERR%
) else (
  echo 运行结束。按任意键关闭窗口...
)
pause >nul
exit /b %ERR%
