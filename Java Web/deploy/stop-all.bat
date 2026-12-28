@echo off
REM Stop frontend (Nginx + Vite), backend; MySQL80 service is kept running.
if not defined NGINX set "NGINX=D:\DevTools\nginx"
cd /d "%NGINX%"
nginx.exe -s quit 2>nul
echo [1/3] Nginx stopped

for /f "tokens=5" %%p in ('netstat -ano ^| findstr ":8080 " ^| findstr "LISTENING"') do taskkill /F /PID %%p >nul 2>&1
echo [2/3] Backend (8080) stopped

for /f "tokens=5" %%p in ('netstat -ano ^| findstr ":5173 " ^| findstr "LISTENING"') do taskkill /F /PID %%p >nul 2>&1
echo [3/3] Vite dev server (5173) stopped

echo MySQL80 service kept running.
