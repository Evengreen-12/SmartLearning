@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

set "CODE=1"
set "JAR=target\smartlearning-live-server-1.0.0.jar"
set "PORT=8081"
set "FOUND_JDK="

if not exist "config\application.properties" (
    echo [FAIL] config\application.properties not found.
    echo        Copy config\application.properties.example and fill DB_PASSWORD, JWT_SECRET_KEY, ZEGO_APP_ID, ZEGO_SERVER_SECRET.
    goto :end_fail
)

rem ---------- 1. Find JDK 17+ (java on PATH may be Java 8, it cannot run this jar) ----------
if exist "config\local.env" (
    for /f "usebackq tokens=1,* delims==" %%A in (`findstr /b /i "JAVA_HOME=" "config\local.env" 2^>nul`) do call :try_jdk "%%B"
)
if not defined FOUND_JDK call :try_jdk "%JAVA_HOME%"
if not defined FOUND_JDK call :try_jdk "D:\jdk-17"
if not defined FOUND_JDK for /d %%D in ("%ProgramFiles%\Java\jdk-*" "%ProgramFiles%\Eclipse Adoptium\jdk-*" "D:\jdk-*" "D:\Java\jdk*") do call :try_jdk "%%~D"

if not defined FOUND_JDK (
    echo [FAIL] JDK 17+ not found. Install JDK 17/21 and set JAVA_HOME in config\local.env.
    goto :end_fail
)
set "JAVA_EXE=%FOUND_JDK%\bin\java.exe"
set "JAVA_HOME=%FOUND_JDK%"
echo [OK]   JDK: %FOUND_JDK%

rem ---------- 2. Already running? ----------
netstat -ano | findstr /r /c:":%PORT% .*LISTENING" >nul
if not errorlevel 1 (
    echo [OK]   Live backend is already running: http://127.0.0.1:%PORT%/api/v1/live/health
    echo        Android emulator: http://10.0.2.2:%PORT%/
    goto :end_ok
)

rem ---------- 3. Build jar if missing ----------
if not exist "%JAR%" (
    echo ===== First run: building with Maven Wrapper ^(skip tests^) =====
    call mvnw.cmd -B -DskipTests package
    if errorlevel 1 (
        echo [FAIL] Maven build failed, see messages above.
        goto :end_fail
    )
)
if not exist "%JAR%" (
    echo [FAIL] Build finished but %JAR% was not found.
    goto :end_fail
)

echo ===== Starting live backend ^(port %PORT%^) =====
echo Local health check:  http://127.0.0.1:%PORT%/api/v1/live/health
echo Android emulator:   http://10.0.2.2:%PORT%/
echo Press Ctrl+C or close this window to stop.
echo.
"%JAVA_EXE%" -jar "%JAR%"
set "CODE=%ERRORLEVEL%"
if not "%CODE%"=="0" goto :end_fail
goto :end

:try_jdk
if "%FOUND_JDK%"=="" if not "%~1"=="" (
    if exist "%~1\bin\java.exe" (
        "%~1\bin\java.exe" -version 2>&1 | findstr /r /c:"version \"1[7-9]\." /c:"version \"2[0-9]\." >nul
        if not errorlevel 1 set "FOUND_JDK=%~1"
    )
)
exit /b 0

:end_fail
echo.
echo Startup failed. Read the messages above.
if "%CODE%"=="" set "CODE=1"
:end
echo %cmdcmdline% | "%SystemRoot%\System32\find.exe" /i "%~nx0" >nul
if not errorlevel 1 pause
exit /b %CODE%

:end_ok
set "CODE=0"
goto :end
