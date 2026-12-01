@echo off
setlocal
cd /d "%~dp0.."
if not exist out (
    call scripts\build.bat || exit /b 1
)
java -cp "out;lib/*" server.Server %*
