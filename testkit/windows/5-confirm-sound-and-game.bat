@echo off
title LionEngine hardware test
cd /d "%~dp0"
runtime\bin\java.exe -cp runner.jar Runner confirm . %*
if not "%1"=="" exit /b %errorlevel%
echo.
pause
