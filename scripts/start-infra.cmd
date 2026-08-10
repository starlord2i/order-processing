@echo off
setlocal
cd /d "%~dp0\.."

echo ==^> Checking Docker...
docker info >nul 2>&1
if errorlevel 1 (
  echo ERROR: Docker is not running.
  echo Start Docker Desktop, wait until it is ready, then re-run this script.
  exit /b 1
)

echo ==^> Starting Kafka + Kafka UI...
docker compose up -d
if errorlevel 1 exit /b 1

echo ==^> Waiting for Kafka UI on http://localhost:8090 ...
for /l %%i in (1,1,60) do (
  curl -sf http://localhost:8090 >nul 2>&1
  if not errorlevel 1 (
    echo Kafka UI is up: http://localhost:8090
    docker compose ps
    exit /b 0
  )
  timeout /t 2 /nobreak >nul
)

echo ERROR: Kafka UI did not become ready in time.
docker compose ps
docker compose logs --tail=80 kafka-ui
exit /b 1
