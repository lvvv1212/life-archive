@echo off
cd /d "%~dp0"
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy Bypass -File "%~dp0LifeArchive.ps1" stop
if errorlevel 1 (
  pause
  exit /b 1
)
exit /b 0
