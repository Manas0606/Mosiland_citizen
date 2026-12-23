@echo off
setlocal DisableDelayedExpansion
pushd "%~dp0" || exit /b 1
if /I "%~1"=="--dst-dev" goto ready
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
REM Update only non-secret DST Dev properties in the local .env; preserve existing credentials.
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; $keys=@('ESIGNET_SERVICE_URL','ESIGNET_AUTHORIZE_URI','ESIGNET_TOKEN_ENDPOINT','ESIGNET_USERINFO_ENDPOINT','ESIGNET_JWKS_URL','ESIGNET_AUD_URL','ESIGNET_TOKEN_ISSUER','ESIGNET_CLIENT_ID','EMPLOYEE_DB_URL','EMPLOYEE_DB_USERNAME'); $desired=@{}; foreach($line in (Get-Content -LiteralPath '.env.example')) { if($line -match '^([A-Z_]+)=(.*)
echo Restart with Java 17 and check the eSignet configuration status in the startup log.
popd
exit /b 0
:failed
echo Configuration transfer failed. Do not start the portal until both configuration and keys are copied.
popd
exit /b 1
 -and $keys -contains $Matches[1]) { $desired[$Matches[1]]=$Matches[2] } }; foreach($key in $keys) { if(!$desired.ContainsKey($key)) { throw 'Missing DST Dev template property' } }; $path=Join-Path (Get-Location).Path '.env'; $lines=@(); if(Test-Path -LiteralPath $path) { $lines=@(Get-Content -LiteralPath $path) }; $oldClient=@($lines | Where-Object { $_ -match '^\s*ESIGNET_CLIENT_ID\s*=' }); if($oldClient.Count -ne 1 -or ($oldClient[0] -split '=',2)[1].Trim().Trim([char]34) -ne $desired['ESIGNET_CLIENT_ID']) { $desired['EMPLOYEE_CERTIFY_SUB_MATCH']='false' }; $seen=@{}; $result=New-Object 'System.Collections.Generic.List[string]'; foreach($line in $lines) { if($line -match '^\s*([A-Z_]+)\s*=') { $key=$Matches[1]; if($desired.ContainsKey($key)) { if(!$seen.ContainsKey($key)) { $result.Add($key+'='+$desired[$key]); $seen[$key]=$true }; continue }; if($key -eq 'ESIGNET_EXPECTED_ISSUER') { $result.Add('ESIGNET_EXPECTED_ISSUER='+($desired['ESIGNET_SERVICE_URL'] -replace '/v1/esignet
echo Restart with Java 17 and check the eSignet configuration status in the startup log.
popd
exit /b 0
:failed
echo Configuration transfer failed. Do not start the portal until both configuration and keys are copied.
popd
exit /b 1
,'')); continue }; if($key -eq 'VITE_ESIGNET_CLIENT_ID') { $result.Add('VITE_ESIGNET_CLIENT_ID='+$desired['ESIGNET_CLIENT_ID']); continue } }; $result.Add($line) }; foreach($key in ($desired.Keys | Sort-Object)) { if(!$seen.ContainsKey($key)) { $result.Add($key+'='+$desired[$key]) } }; $tmp=$path+'.dst-tmp'; try { [IO.File]::WriteAllLines($tmp,$result.ToArray(),(New-Object System.Text.UTF8Encoding($false))); Move-Item -LiteralPath $tmp -Destination $path -Force } finally { if(Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force } }"
if errorlevel 1 goto failed
echo DST Dev URL, Client ID and database connection defaults updated in .env.
echo Existing database password and private JWK were not changed.
echo Ensure the private JWK is registered for this Client ID.
echo Restart with Java 17 and check the eSignet configuration status in the startup log.
popd
exit /b 0
:failed
echo Configuration transfer failed. Do not start the portal until both configuration and keys are copied.
popd
exit /b 1
