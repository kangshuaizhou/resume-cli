@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo Starting resume-cli Desktop...
echo.
if not exist "target\resume-cli.jar" (
  echo Packaging first...
  call mvn -q -DskipTests package
)
java -Dfile.encoding=UTF-8 -Dloader.main=com.resume.cli.desktop.ResumeDesktopMain -jar target\resume-cli.jar
pause
