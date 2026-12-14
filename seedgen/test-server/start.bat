@echo off
setlocal

cd /d "%~dp0" || exit /b 1
for %%S in (1 2 3) do (
    start "Seedgen server %%S" /D "server%%S" java -Xmx1536M -jar "..\minecraft-server-26.3.jar" nogui
)
start "Seedgen Velocity" /D "velocity" java -Xmx512M -jar "..\velocity-4.4.0-1.jar"
