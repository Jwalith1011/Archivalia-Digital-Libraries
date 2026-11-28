@echo off
title Stop E-Library Services
echo Stopping all microservices on ports 8761, 8080, 8081, 8082, 8083, 8084...
powershell -Command "@(8761, 8080, 8081, 8082, 8083, 8084) | ForEach-Object { $p = Get-NetTCPConnection -LocalPort $_ -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique; if ($p) { Stop-Process -Id $p -Force; Write-Output ('Killed port ' + $_ + ' PID ' + $p) } }"
echo Done!
pause