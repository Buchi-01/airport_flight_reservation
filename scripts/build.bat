@echo off
setlocal
cd /d "%~dp0.."
if not exist out mkdir out
javac -cp "lib/*" -d out common\*.java server\*.java client\*.java
if errorlevel 1 (
    echo Build failed.
    exit /b 1
)
echo Build succeeded. Output written to out\
