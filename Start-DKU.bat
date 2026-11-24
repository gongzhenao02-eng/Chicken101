@echo off
setlocal
cd /d "%~dp0"
set "DKU_JAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "DKU_JAVA=%JAVA_HOME%\bin\java.exe"
"%DKU_JAVA%" -version >nul 2>&1
if errorlevel 1 (
    echo Java 17 or newer is required. Install a JDK to run the source version.
    pause
    exit /b 1
)
if exist "DKU-Online.jar" (
    "%DKU_JAVA%" -jar "DKU-Online.jar"
) else if exist "dist\DKU-Online.jar" (
    "%DKU_JAVA%" -jar "dist\DKU-Online.jar"
) else if exist "tools\Build.java" (
    "%DKU_JAVA%" "tools\Build.java" --run
) else (
    echo DKU-Online.jar is missing. Extract the complete download and try again.
    pause
    exit /b 1
)
if errorlevel 1 (
    echo Startup failed. Java 17 or newer is required. See the error above.
    pause
    exit /b 1
)
