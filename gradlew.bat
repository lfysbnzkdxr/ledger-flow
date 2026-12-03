@rem Local Gradle launcher for Bookkeeping.
@rem Uses the Gradle 9.6.1 distribution already installed on this machine.
@echo off
setlocal
set GRADLE_CMD=E:\gradle-home\wrapper\dists\gradle-9.6.1-bin\4ticwg1pgcbps2hj28r8so764\gradle-9.6.1\bin\gradle.bat
if not exist "%GRADLE_CMD%" (
  echo [ERROR] Local Gradle not found: %GRADLE_CMD%
  exit /b 1
)
call "%GRADLE_CMD%" %*
endlocal
