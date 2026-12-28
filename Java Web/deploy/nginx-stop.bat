@echo off
REM Gracefully stop Nginx
if not defined NGINX set "NGINX=D:\DevTools\nginx"
cd /d "%NGINX%"
nginx.exe -s quit
echo Nginx stopped
