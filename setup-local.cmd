@echo off
setlocal DisableDelayedExpansion
if "%~1"=="" (
    echo Usage: setup-local.cmd "C:\path\to\working-portal"
    exit /b 1
)
set "SOURCE=%~f1"
if not exist "%SOURCE%\.env" if not exist "%SOURCE%\secrets\client.jwk" (
    echo No local configuration or default signing key found in the source project.
    echo Choose the local folder where eSignet sign-in already works.
    exit /b 1
)
pushd "%~dp0" || exit /b 1
if /I "%SOURCE%"=="%CD%" (
    echo Choose the previous working portal, not this project.
    popd
    exit /b 1
)
if exist ".env" goto confirm
if exist "secrets\" goto confirm
goto transfer
:confirm
choice /C YN /N /M "Copy the working configuration and replace matching local key files? [Y/N] "
if errorlevel 2 (
    echo Cancelled. No files changed.
    popd
    exit /b 1
)
:transfer
if exist "%SOURCE%\.env" (
    copy /Y "%SOURCE%\.env" ".env" >nul
    if errorlevel 1 goto failed
) else (
    echo Source has no .env. Check that the current configuration uses the same registered client.
)
if exist "%SOURCE%\secrets\" (
    robocopy "%SOURCE%\secrets" "secrets" /E /IS /IT /R:1 /W:1 /NFL /NDL /NJH /NJS /NP >nul
    if errorlevel 8 goto failed
) else (
    echo Source has no secrets folder. Its configuration must supply an inline key or an external key path.
)
if exist "secrets\client.jwk" (
    echo Default private key file is present.
) else (
    echo Default private key file not found. Check the configured key source.
)
echo Local transfer completed. No credentials were printed or committed.
echo Restart with Java 17 and check the eSignet configuration status in the startup log.
popd
exit /b 0
:failed
echo Configuration transfer failed. Do not start the portal until both configuration and keys are copied.
popd
exit /b 1
