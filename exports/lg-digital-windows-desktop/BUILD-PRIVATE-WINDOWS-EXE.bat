@echo off
setlocal
cd /d "%~dp0"

echo ============================================================================
echo  Building LG Digital Private Windows Installer (.exe) & Portable (.exe)
echo ============================================================================
echo.

if not exist "node_modules" (
  call npm install
  if errorlevel 1 (
    echo [ERROR] npm install failed.
    pause
    exit /b 1
  )
)

echo Running safety verification tests...
call npm test
if errorlevel 1 (
  echo [ERROR] Tests failed. Fix errors before packaging.
  pause
  exit /b 1
)

echo Enabling private owner live mode flag for this private local .exe build...
echo {"privateOwnerLiveEnabled": true} > src\main\private-owner-mode.json

call npm run build:win
set BUILD_RC=%ERRORLEVEL%

del /q src\main\private-owner-mode.json >nul 2>nul

if not "%BUILD_RC%"=="0" (
  echo [ERROR] Windows .exe build failed.
  pause
  exit /b %BUILD_RC%
)

echo.
echo [SUCCESS] Your private Windows installer & portable .exe are ready in: dist\
pause
endlocal
