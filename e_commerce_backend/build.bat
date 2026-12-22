@echo off
gcc -O2 -Wall -o server.exe server.c -lws2_32
if errorlevel 1 (
  echo Build failed.
  exit /b 1
)
echo Build OK: server.exe
