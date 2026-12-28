@echo off
REM ============================================================
REM  Restart (or start) Spring Boot backend on 8080.
REM  Loads Alipay sandbox env first, so ALIPAY_ENABLED / keys
REM  are injected into the new JVM process.
REM  Usage: deploy\restart-backend.bat   (or run from start.bat)
REM ============================================================
call "%~dp0alipay-env.bat"
cd /d "%~dp0..\movie-ticket-backend"
if not defined JAVA_HOME set "JAVA_HOME=D:\DevTools\jdk17"
if not defined MAVEN_HOME set "MAVEN_HOME=D:\DevTools\maven"
call "%MAVEN_HOME%\bin\mvn.cmd" -B spring-boot:run
