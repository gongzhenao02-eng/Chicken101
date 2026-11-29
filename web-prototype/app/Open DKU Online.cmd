@echo off
cd /d "%~dp0"
where node >nul 2>&1 || (echo Install Node.js to run this prototype. ^& pause ^& exit /b 1)
node server.mjs --open
pause
