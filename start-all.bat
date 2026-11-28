@echo off
title E-Library Microservices Startup
echo ======================================================================
echo Starting Enterprise Academic E-Library System Microservices...
echo ======================================================================

if "%JWT_SECRET%"=="" (
    echo [ERROR] JWT_SECRET environment variable is not set!
    echo Set a shared secret of at least 32 characters before launching:
    echo   PowerShell: $env:JWT_SECRET="your-32-plus-character-random-secret"
    echo   CMD:        set JWT_SECRET=your-32-plus-character-random-secret
    pause
    exit /b 1
)

echo [1/6] Starting Eureka Server on port 8761...
start "Eureka-Server-8761" java -jar eureka-server\target\eureka-server-0.0.1-SNAPSHOT.jar
timeout /t 10 /nobreak >nul

echo [2/6] Starting Auth Service on port 8081...
start "Auth-Service-8081" java -jar auth-service\target\auth-service-0.0.1-SNAPSHOT.jar
timeout /t 6 /nobreak >nul

echo [3/6] Starting Book Service on port 8082...
start "Book-Service-8082" java -jar book-service\target\book-service-0.0.1-SNAPSHOT.jar
timeout /t 6 /nobreak >nul

echo [4/6] Starting Borrow Service on port 8083...
start "Borrow-Service-8083" java -jar borrow-service\target\borrow-service-0.0.1-SNAPSHOT.jar
timeout /t 6 /nobreak >nul

echo [5/6] Starting Fine Service on port 8084...
start "Fine-Service-8084" java -jar fine-service\target\fine-service-0.0.1-SNAPSHOT.jar
timeout /t 6 /nobreak >nul

echo [6/6] Starting API Gateway on port 8080...
start "API-Gateway-8080" java -jar api-gateway\target\api-gateway-0.0.1-SNAPSHOT.jar
timeout /t 8 /nobreak >nul

echo ======================================================================
echo All microservices launched!
echo Eureka Dashboard: http://localhost:8761
echo API Gateway:      http://localhost:8080
echo Opening Frontend in default browser...
start http://localhost:8080
echo ======================================================================
pause