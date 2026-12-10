@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"

set "CODE=1"
set "PS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%PS%" set "PS=%SystemRoot%\SysWOW64\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%PS%" for %%I in (powershell.exe) do set "PS=%%~$PATH:I"
if not exist "%PS%" (
    echo [FAIL] powershell.exe not found. Please install Windows PowerShell.
    goto :end_fail
)

"%PS%" -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\run.ps1" %*
set "CODE=%ERRORLEVEL%"
if not "%CODE%"=="0" goto :end_fail

echo.
echo Backend is ready. See addresses above.
goto :end

:end_fail
echo.
echo Startup failed. Read the messages above.
if "%CODE%"=="" set "CODE=1"

:end
echo %cmdcmdline% | find /i "%~nx0" >nul
if not errorlevel 1 pause
exit /b %CODE%
