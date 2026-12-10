@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo  Baue die Now-Playing-Mod fuer alle Minecraft-Versionen ...
if not exist "runtime\jdk\bin\java.exe" (
  echo  Lade Java 25 ^(einmalig^) ...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; $u='https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jdk/hotspot/normal/eclipse'; New-Item -ItemType Directory -Force runtime | Out-Null; Invoke-WebRequest $u -OutFile runtime\jdk.zip; Expand-Archive runtime\jdk.zip runtime\jdk-tmp -Force; $d=Get-ChildItem runtime\jdk-tmp | Select-Object -First 1; Move-Item $d.FullName runtime\jdk; Remove-Item runtime\jdk-tmp,runtime\jdk.zip -Recurse -Force"
)
set "JAVA_HOME=%~dp0runtime\jdk"
if exist dist rmdir /s /q dist
call gradlew.bat build --continue --no-daemon --console=plain > build-log.txt 2>&1
echo.
echo  Fertig gebaut:
dir /b dist 2>nul
echo.
type build-log.txt | findstr /C:"BUILD" /C:"FAILED"
echo  Details: build-log.txt
if "%1"=="" pause
