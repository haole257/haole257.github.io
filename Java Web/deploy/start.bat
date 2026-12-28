@echo off
setlocal
REM ============================================================
REM  Movie Ticket System - One-click start (frontend + backend)
REM  Usage:  start.bat          -> production (Vue dist + Nginx + Spring Boot)
REM          start.bat dev      -> development (Vite 5173 + Spring Boot 8080)
REM          set MT_NO_BROWSER=1  -> do not open browser automatically
REM ============================================================

REM Project root = parent folder of this deploy script (auto-detected, works from any clone path)
for %%I in ("%~dp0..") do set "ROOT=%%~fI"
set "BACKEND=%ROOT%\movie-ticket-backend"
set "FRONTEND=%ROOT%\movie-ticket-frontend"
REM Tool paths: system env vars take priority; otherwise use the defaults below
if not defined NGINX set "NGINX=D:\DevTools\nginx"
if not defined JAVA_HOME set "JAVA_HOME=D:\DevTools\jdk17"
if not defined MAVEN_HOME set "MAVEN_HOME=D:\DevTools\maven"
set "MVN=%MAVEN_HOME%\bin\mvn.cmd"
set "CURL=C:\Windows\System32\curl.exe"
set "MODE=prod"
if /i "%~1"=="dev" set "MODE=dev"
if /i "%~1"=="-dev" set "MODE=dev"
if /i "%~1"=="/dev" set "MODE=dev"

echo ============================================================
echo   Movie Ticket System - One-click Start [%MODE%]
echo ============================================================

REM ---------- [1/4] MySQL (detect by port, no service-control command) ----------
netstat -ano | findstr ":3306 " | findstr "LISTENING" >nul
if %errorlevel%==0 (
  echo [1/4] MySQL already listening on 3306 - skip
) else (
  net start MySQL80 >nul 2>&1
  if %errorlevel%==0 (echo [1/4] MySQL80 started) else (echo [ERROR] Cannot start MySQL80 & exit /b 1)
)

REM ---------- Alipay sandbox env (optional, keys are git-ignored) ----------
if exist "%~dp0alipay-env.bat" call "%~dp0alipay-env.bat"

REM ---------- [2/4] Spring Boot backend (8080) ----------
REM Detect by HTTP availability; netstat ":80 " would also match remote :80 of unrelated connections
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1:8080/api/movies" >nul 2>&1
if %errorlevel%==0 (
  echo [2/4] Backend already running on 8080 - skip
) else (
  start "movie-backend" /D "%BACKEND%" cmd /k "%MVN% -B spring-boot:run"
  echo [2/4] Backend starting on 127.0.0.1:8080 ...
)

set TRIES=0
:WAIT_BACKEND
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1:8080/api/movies" >nul 2>&1
if %errorlevel%==0 goto BACKEND_OK
set /a TRIES+=1
if %TRIES% GEQ 90 (echo [ERROR] Backend health check timeout & exit /b 1)
ping -n 2 127.0.0.1 >nul
goto WAIT_BACKEND
:BACKEND_OK
echo       Backend is ready.

if "%MODE%"=="dev" goto DEV_FRONTEND

REM ---------- [3/4] Frontend build (production) ----------
if exist "%FRONTEND%\dist\index.html" (
  echo [3/4] Frontend dist found - skip build
) else (
  echo [3/4] Building frontend ...
  pushd "%FRONTEND%"
  if not exist "node_modules" call npm install --registry=https://registry.npmmirror.com --no-audit --no-fund
  call npm run build
  popd
)
if not exist "%FRONTEND%\dist\index.html" (echo [ERROR] Frontend build failed & exit /b 1)

REM ---------- [4/4] Nginx (serves dist on port 80) ----------
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1/" >nul 2>&1
if %errorlevel%==0 (
  echo [4/4] Nginx already running on port 80 - skip
) else (
  start "movie-nginx" /D "%NGINX%" "%NGINX%\nginx.exe"
  echo [4/4] Nginx starting on port 80 ...
)

set TRIES=0
:WAIT_FRONT
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1/" >nul 2>&1
if %errorlevel%==0 goto FRONT_OK
set /a TRIES+=1
if %TRIES% GEQ 30 (echo [ERROR] Frontend health check timeout & exit /b 1)
ping -n 2 127.0.0.1 >nul
goto WAIT_FRONT
:FRONT_OK

echo.
echo ------------------------------------------------------------
echo   Frontend : http://127.0.0.1          (Vue 3 dist via Nginx)
echo   API      : http://127.0.0.1/api      (proxy to 127.0.0.1:8080)
echo   Doc      : http://127.0.0.1/doc.html
echo   Backend  : http://127.0.0.1:8080
echo   User     : zhangsan / 123456
echo   Admin    : admin / Admin@123
echo   Mode     : production   ^(use "start.bat dev" for Vite HMR^)
echo ------------------------------------------------------------
if not "%MT_NO_BROWSER%"=="1" start "" http://127.0.0.1
goto END

REM ---------- Development mode: Vite dev server (5173) ----------
:DEV_FRONTEND
echo [3/4] Preparing Vite dev server ...
if not exist "%FRONTEND%\node_modules" (
  pushd "%FRONTEND%"
  call npm install --registry=https://registry.npmmirror.com --no-audit --no-fund
  popd
)
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1:5173/" >nul 2>&1
if %errorlevel%==0 (
  echo [4/4] Vite already running on 5173 - skip
) else (
  start "movie-frontend-dev" /D "%FRONTEND%" cmd /k "npm run dev"
  echo [4/4] Vite dev server starting on 5173 ...
)

set TRIES=0
:WAIT_VITE
"%CURL%" -s -o nul --max-time 2 "http://127.0.0.1:5173/" >nul 2>&1
if %errorlevel%==0 goto VITE_OK
set /a TRIES+=1
if %TRIES% GEQ 60 (echo [ERROR] Vite health check timeout & exit /b 1)
ping -n 2 127.0.0.1 >nul
goto WAIT_VITE
:VITE_OK

echo.
echo ------------------------------------------------------------
echo   Frontend : http://127.0.0.1:5173    (Vite dev + HMR)
echo   API      : http://127.0.0.1:5173/api  (Vite Proxy -^> 8080)
echo   Backend  : http://127.0.0.1:8080
echo   Doc      : http://127.0.0.1:8080/doc.html
echo   User     : zhangsan / 123456
echo   Admin    : admin / Admin@123
echo   Mode     : development
echo ------------------------------------------------------------
if not "%MT_NO_BROWSER%"=="1" start "" http://127.0.0.1:5173
goto END

:END
endlocal
echo All services are up. Use deploy\stop-all.bat to stop them.
