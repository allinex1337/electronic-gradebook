@echo off
setlocal
cd /d "%~dp0"
if not exist "target\gradebook-1.0.0.jar" (
  echo Run mvn clean verify to build the application first.
  exit /b 1
)
set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
echo Open http://127.0.0.1:8080 when the server is ready.
echo Press Ctrl+C to stop.
"%JAVA_EXE%" -jar "target\gradebook-1.0.0.jar" --gradebook.demo=true %*
exit /b %ERRORLEVEL%
