@echo off
REM Start Nginx (Windows), listen on port 80
if not defined NGINX set "NGINX=D:\DevTools\nginx"
cd /d "%NGINX%"
start "" nginx.exe
echo Nginx started: http://127.0.0.1
