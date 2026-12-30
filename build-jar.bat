@echo off
setlocal
title MarkLine - build jar
cd /d "%~dp0"

if not exist "gradlew.bat" goto not_extracted
if not exist "src\main\java\com\markline\WalkMap.java" goto not_extracted
if exist ".jdk\bin\java.exe" goto build

echo [1/2] Downloading Java 25 (about 200 MB, only the first time)...
if exist ".jdk-tmp" rmdir /s /q ".jdk-tmp"
if exist ".jdk" rmdir /s /q ".jdk"
"%SystemRoot%\System32\curl.exe" -fL --retry 5 --retry-delay 5 -o "jdk-download.zip" "https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jdk/hotspot/normal/eclipse"
if errorlevel 1 goto java_failed
mkdir ".jdk-tmp"
"%SystemRoot%\System32\tar.exe" -xf "jdk-download.zip" -C ".jdk-tmp"
if errorlevel 1 goto java_failed
for /d %%D in (".jdk-tmp\*") do move "%%D" ".jdk" >nul
rmdir /s /q ".jdk-tmp"
del "jdk-download.zip"
if not exist ".jdk\bin\java.exe" goto java_failed

:build
set "JAVA_HOME=%~dp0.jdk"
set TRY=1

:again
echo.
echo [2/2] Building the mod, try %TRY% of 3. The first time takes several minutes...
call gradlew.bat build --no-daemon
if not errorlevel 1 goto done
if "%TRY%"=="3" goto build_failed
set /a TRY+=1
echo Failed. Trying again in 60 seconds...
"%SystemRoot%\System32\timeout.exe" /t 60 /nobreak
goto again

:done
copy /y "build\libs\markline-*.jar" "." >nul
echo.
echo ============================================
echo  DONE. The markline .jar is in this folder.
echo  Copy it to your Minecraft "mods" folder.
echo ============================================
start "" explorer "%~dp0."
pause
exit /b 0

:not_extracted
echo Please extract the WHOLE zip first, then run this file from the "markline" folder.
pause
exit /b 1

:java_failed
echo.
echo Could not download or unpack Java. Check the internet connection and run this file again.
pause
exit /b 1

:build_failed
echo.
echo BUILD FAILED. Copy the text above and send it to Claude.
pause
exit /b 1
