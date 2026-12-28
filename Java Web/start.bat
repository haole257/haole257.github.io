@echo off
REM One-click start for the whole system (frontend + backend).
REM Usage: start.bat  /  start.bat dev
call "%~dp0deploy\start.bat" %*
