@echo off
setlocal DisableDelayedExpansion
if "%~1"=="" (
    echo Usage: setup-local.cmd "C:\path\to\working-portal"
    exit /b 1
)
set "SOURCE=%~f1"
if not exist "%SOURCE%\.env" (
    echo No .env found in the specified source project.
    echo Use the folder containing the working portal's actual .env file.
    exit /b 1
)
pushd "%~dp0" || exit /b 1
if /I "%SOURCE%"=="%CD%" (
    echo Choose the previous working portal, not this project.
    popd
    exit /b 1
)
if exist ".env" (
    choice /C YN /N /M "Replace the local .env with the working portal configuration? [Y/N] "
    if errorlevel 2 goto keys
)
copy /Y "%SOURCE%\.env" ".env" >nul
if errorlevel 1 goto failed
:keys
if exist "%SOURCE%\secrets\" (
    robocopy "%SOURCE%\secrets" "secrets" /E /XC /XN /XO /NFL /NDL /NJH /NJS /NP >nul
    if errorlevel 8 goto failed
) else (
    echo Source has no secrets folder. Check whether it uses an inline key or an external key file.
)
if exist "secrets\client.jwk" (
    echo Default private key file exists.
) else (
    echo Default private key file not found. Check the configured key source in .env.
)
echo Local configuration copied. Existing key files were not overwritten.
echo Start the application with Java 17 and inspect the eSignet startup status.
popd
exit /b 0
:failed
echo Configuration copy failed. Check folder permissions and source location.
popd
exit /b 1
