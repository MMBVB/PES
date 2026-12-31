@echo off
setlocal
set APP_HOME=%~dp0
set DIST_NAME=gradle-8.14.9-bin
set DIST_DIR=gradle-8.14.9
set DIST_URL=https://services.gradle.org/distributions/gradle-8.14.9-bin.zip
set EXPECTED_SHA=a74b0d619ee5e00f660528209c00d653b176ff2bdd98f449573c5817c74cb8ff
if not defined GRADLE_USER_HOME set GRADLE_USER_HOME=%USERPROFILE%\.gradle
set INSTALL_DIR=%GRADLE_USER_HOME%\pes-wrapper\%DIST_NAME%
set GRADLE_BIN=%INSTALL_DIR%\%DIST_DIR%\bin\gradle.bat
set CHECKSUM_FILE=%INSTALL_DIR%\.distribution.sha256
set INSTALLED_SHA=
if exist "%CHECKSUM_FILE%" for /f %%A in ('type "%CHECKSUM_FILE%"') do set INSTALLED_SHA=%%A
if exist "%GRADLE_BIN%" if /I "%INSTALLED_SHA%"=="%EXPECTED_SHA%" goto runGradle
if exist "%INSTALL_DIR%" rmdir /s /q "%INSTALL_DIR%"
mkdir "%INSTALL_DIR%"
echo Downloading pinned Gradle distribution: %DIST_NAME%
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $u='%DIST_URL%'; $z=Join-Path '%INSTALL_DIR%' 'gradle.zip'; Invoke-WebRequest -Uri $u -OutFile $z; $actual=(Get-FileHash -Algorithm SHA256 $z).Hash.ToLowerInvariant(); if ($actual -ne '%EXPECTED_SHA%') { Remove-Item $z -Force; throw 'Gradle distribution checksum mismatch; refusing to execute it.' }; Expand-Archive -Path $z -DestinationPath '%INSTALL_DIR%' -Force; Remove-Item $z -Force; Set-Content -NoNewline -Path '%CHECKSUM_FILE%' -Value '%EXPECTED_SHA%'"
if errorlevel 1 exit /b 1
:runGradle
call "%GRADLE_BIN%" -p "%APP_HOME%" %*
exit /b %ERRORLEVEL%
