@echo off
setlocal
cd /d "%~dp0"

where mvn >nul 2>nul
if errorlevel 1 (
    echo Maven was not found. Install Maven and add mvn to PATH.
    exit /b 1
)

call mvn -q clean package
if errorlevel 1 (
    echo Build failed. See the Maven output above.
    exit /b 1
)

if not exist "target\zSkins-1.0.2.jar" (
    echo Build completed, but target\zSkins-1.0.2.jar was not found.
    exit /b 1
)

copy /y "target\zSkins-1.0.2.jar" "zSkins-1.0.2.jar" >nul
if errorlevel 1 (
    echo Could not copy the jar to the project root.
    exit /b 1
)

echo Built zSkins-1.0.2.jar
endlocal
