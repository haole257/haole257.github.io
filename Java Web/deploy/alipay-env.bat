@echo off
REM ============================================================
REM  Alipay sandbox environment loader (auto-called by start.bat)
REM  Keys are plain single-line base64, without PEM header/footer.
REM  Key files stay in deploy\alipay-keys and are git-ignored.
REM ============================================================
set "KEYS=%~dp0alipay-keys"

set "ALIPAY_APP_ID=9021000175614375"
REM Merchant PID is only for display; fill your own PID here if needed (blank is fine)
set "ALIPAY_PID="

if exist "%KEYS%\app_private_key.txt" (
  for /f "usebackq delims=" %%i in ("%KEYS%\app_private_key.txt") do set "ALIPAY_PRIVATE_KEY=%%i"
)
if exist "%KEYS%\alipay_public_key.txt" (
  for /f "usebackq delims=" %%i in ("%KEYS%\alipay_public_key.txt") do set "ALIPAY_PUBLIC_KEY=%%i"
)

REM Only switch to real sandbox after the Alipay public key has been filled in.
if defined ALIPAY_PRIVATE_KEY if defined ALIPAY_PUBLIC_KEY set "ALIPAY_ENABLED=true"
if defined ALIPAY_ENABLED (
  echo       Alipay sandbox : ENABLED ^(APPID %ALIPAY_APP_ID%^)
) else (
  echo       Alipay sandbox : LOCAL_MOCK ^(fill alipay_public_key.txt to enable^)
)
