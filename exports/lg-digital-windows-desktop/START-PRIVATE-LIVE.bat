@echo off
setlocal
cd /d "%~dp0"

echo ============================================================================
echo  LG Digital Desktop - PRIVATE OWNER LIVE BUILD (4 Exchanges: USD + CAD)
echo  Kraken Pro | Coinbase Advanced | NDAX Canada | Gemini ActiveTrader
echo ============================================================================
echo.

where node >nul 2>nul
if errorlevel 1 (
  echo [ERROR] Node.js 22+ is required. Download from https://nodejs.org/
  pause
  exit /b 1
)

if not exist "node_modules" (
  echo Installing Electron desktop runtime (first run only)...
  call npm install
  if errorlevel 1 (
    echo [ERROR] npm install failed.
    pause
    exit /b 1
  )
)

echo Running automated 4-exchange safety & USD/CAD verification tests...
call npm test
if errorlevel 1 (
  echo [ERROR] Safety tests failed. Aborting launch.
  pause
  exit /b 1
)

echo Launching LG Digital Private Live Desktop...
set LG_PRIVATE_OWNER_LIVE=1
call npm run start:private
endlocal
