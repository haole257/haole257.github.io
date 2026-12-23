@echo off
setlocal
set "MINGW_ROOT=C:\Program Files\compiler\mingw64"
set "GCC=%MINGW_ROOT%\bin\gcc.exe"
if not exist "%GCC%" set "GCC=gcc"
set "OPENSSL_ROOT=%MINGW_ROOT%\opt"
if not exist "%OPENSSL_ROOT%\include\openssl\evp.h" (
  for %%d in ("%GCC%") do set "OPENSSL_ROOT=%%~dpd..\opt"
)
if not exist "%OPENSSL_ROOT%\include\openssl\evp.h" (
  echo OpenSSL headers not found. Please install MinGW OpenSSL under opt\include.
  exit /b 1
)
"%GCC%" -O2 -Wall -I "%OPENSSL_ROOT%\include" -L "%OPENSSL_ROOT%\lib" -o server.exe server.c -lws2_32 -lwinhttp -lcrypto
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)
if exist "%OPENSSL_ROOT%\bin\libcrypto-3-x64.dll" (
  if not exist "libcrypto-3-x64.dll" copy /Y "%OPENSSL_ROOT%\bin\libcrypto-3-x64.dll" "." >nul
)
echo Build OK: server.exe
