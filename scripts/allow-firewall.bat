@echo off
setlocal
set PORT=%~1
if "%PORT%"=="" set PORT=5000

echo Adding Windows Firewall inbound rule for Airport Server (TCP port %PORT%)...
netsh advfirewall firewall add rule name="Airport Reservation Server (TCP %PORT%)" dir=in action=allow protocol=TCP localport=%PORT%
if errorlevel 1 (
    echo.
    echo Failed. Right-click this script and choose "Run as administrator".
    exit /b 1
)
echo Done. Other PCs on the same Wi-Fi/LAN can now connect on TCP port %PORT%.
