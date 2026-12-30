@echo off
pwsh.exe -NoLogo -NoProfile -Sta -File "%~dp0Upload-Photos.ps1"
if errorlevel 1 echo Upload did not finish.
pause
