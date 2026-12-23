@echo off
setlocal DisableDelayedExpansion
pushd "%~dp0" || exit /b 1
set "SOURCE="
if not "%~1"=="" set "SOURCE=%~f1"
if defined SOURCE goto validate
if exist ".env" if exist "secrets\client.jwk" goto ready
if exist "%~dp0Mosiland_citizen.zip" set "SOURCE=%~dp0Mosiland_citizen.zip"
if not defined SOURCE if exist "%~dp0..\Mosiland_citizen.zip" set "SOURCE=%~dp0..\Mosiland_citizen.zip"
if not defined SOURCE if exist "%USERPROFILE%\Downloads\Mosiland_citizen.zip" set "SOURCE=%USERPROFILE%\Downloads\Mosiland_citizen.zip"
if not defined SOURCE (
    echo Place the original Mosiland_citizen.zip beside the project, or run:
    echo setup-local.cmd "C:\path\to\Mosiland_citizen.zip"
    popd
    exit /b 1
)
:validate
if /I "%SOURCE:~-4%"==".zip" goto validatezip
if not exist "%SOURCE%\.env" if not exist "%SOURCE%\secrets\client.jwk" (
    echo No local configuration or default signing key found in the source project.
    popd
    exit /b 1
)
goto checkdestination
:validatezip
if not exist "%SOURCE%" (
    echo The specified ZIP does not exist.
    popd
    exit /b 1
)
:checkdestination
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
if /I "%SOURCE:~-4%"==".zip" goto transferzip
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
goto complete
:transferzip
REM Extract only the two expected runtime files; never unpack executable or project files.
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.IO.Compression.FileSystem; $temp=Join-Path ([IO.Path]::GetTempPath()) ('mosiland-'+[Guid]::NewGuid()); New-Item -ItemType Directory -Path $temp | Out-Null; try { $zip=[IO.Compression.ZipFile]::OpenRead($env:SOURCE); try { $envEntries=@($zip.Entries | Where-Object { $_.FullName -in @('.env','Mosiland_citizen/.env') }); $keyEntries=@($zip.Entries | Where-Object { $_.FullName -in @('secrets/client.jwk','Mosiland_citizen/secrets/client.jwk') }); if($envEntries.Count -ne 1 -or $keyEntries.Count -ne 1) { throw 'ZIP format does not match the working Citizen Portal' }; if($envEntries[0].Length -gt 1048576 -or $keyEntries[0].Length -gt 1048576) { throw 'Configuration file is too large' }; $envFile=Join-Path $temp '.env'; $keyFile=Join-Path $temp 'client.jwk'; [IO.Compression.ZipFileExtensions]::ExtractToFile($envEntries[0],$envFile); [IO.Compression.ZipFileExtensions]::ExtractToFile($keyEntries[0],$keyFile); $jwk=Get-Content -LiteralPath $keyFile -Raw | ConvertFrom-Json; if($jwk.kty -ne 'RSA' -or !$jwk.d -or !$jwk.n -or !$jwk.e -or !$jwk.kid) { throw 'Invalid RSA private JWK' }; if(!(Select-String -LiteralPath $envFile -Pattern '^ESIGNET_CLIENT_ID=.+' -Quiet)) { throw 'Missing client configuration' }; New-Item -ItemType Directory -Path 'secrets' -Force | Out-Null; Copy-Item -LiteralPath $keyFile -Destination 'secrets\client.jwk' -Force; Copy-Item -LiteralPath $envFile -Destination '.env' -Force } finally { $zip.Dispose() } } finally { Remove-Item -LiteralPath $temp -Recurse -Force -ErrorAction SilentlyContinue }"
if errorlevel 1 goto failed
:complete
echo Local transfer completed. No credentials were printed or committed.
:ready
echo Existing eSignet configuration and key are ready. Set the Employee database properties in .env.
echo Restart with Java 17 and check the eSignet configuration status in the startup log.
popd
exit /b 0
:failed
echo Configuration transfer failed. Do not start the portal until both configuration and keys are copied.
popd
exit /b 1
