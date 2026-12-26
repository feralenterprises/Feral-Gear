@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Feral Gear - RuneLite playtest
if not exist "%~dp0Start-FeralGear.ps1" (
    echo Extract the entire ZIP before launching Feral Gear.
    pause
    exit /b 1
)
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0Start-FeralGear.ps1"
set "result=%ERRORLEVEL%"
if not "%result%"=="0" (
    echo Feral Gear stopped. See the error above.
    pause
)
exit /b %result%
