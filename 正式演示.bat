@echo off
chcp 65001 >nul
cd /d "%~dp0"
set JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8
echo.
echo ========== resume-cli demo ==========
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0demo-record.ps1" %*
set ERR=%ERRORLEVEL%
echo.
if %ERR% neq 0 (echo FAILED %ERR%) else (echo DONE)
pause
exit /b %ERR%
