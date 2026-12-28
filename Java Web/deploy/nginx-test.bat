@echo off
REM Validate nginx.conf syntax
if not defined NGINX set "NGINX=D:\DevTools\nginx"
cd /d "%NGINX%"
nginx.exe -t
