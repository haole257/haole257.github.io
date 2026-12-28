@echo off
REM Test config then hot reload
if not defined NGINX set "NGINX=D:\DevTools\nginx"
cd /d "%NGINX%"
nginx.exe -t
if %errorlevel%==0 (
  nginx.exe -s reload
  echo Nginx reloaded
) else (
  echo Config test FAILED, reload aborted
  exit /b 1
)
