@echo off
cd /d "%~dp0"
runtime\bin\java.exe -Djdk.util.jar.version=21 --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -cp "lib/*" com.b3dgs.lionengine.showcase.ridge.app.WindfallRidge
if errorlevel 1 pause
