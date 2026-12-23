# Mosiland Employee Portal

Java 17, Spring Boot and Vaadin Flow portal for consent-based identity verification through eSignet. Includes the selected cosmic design, a three-second welcome intro, six languages and a consented identity profile. The Employee Portal adds a demo employment registration form and writes to the existing Inji Certify employee table.

## Local setup

Requires JDK 17, Maven 3.9+, Node.js 22 for the Vaadin build, access to eSignet and a registered relying-party client. Copy .env.example to .env and configure the client ID, provider endpoints and signing JWK (default secrets/client.jwk). If migrating an existing working portal, copy its actual .env and secrets directory instead. On Windows, run `setup-local.cmd` from this repository. It automatically finds the original `Mosiland_citizen.zip` in the project folder, its parent directory or Downloads. Alternatively run `setup-local.cmd "C:\path\to\Mosiland_citizen.zip"` or `setup-local.cmd "C:\path\to\working-portal"`. ZIP setup reads only `.env` and `secrets/client.jwk` and validates the key before copying; it never extracts source code or generated content. This copies configuration and its matching key files locally as one setup operation. If local configuration or a secrets directory already exists, it asks before replacing matching files. A source with the default key but no .env can also be copied; ensure the registered client configuration matches. If a key is configured outside the source secrets directory, make sure the configured path remains accessible. Relative paths outside secrets/ may need updating after migration. The helper never prints credentials or commits files. The example file is not loaded as runtime configuration. Never commit real credentials.

### DST Dev environment

The tracked defaults and .env.example are configured for the DST Dev issuer (`https://esignet-mosipid.dst-dev.mosip.net`) and the `inji_certify_employee` database at `postgres.dst-dev.mosip.net:5432`. The actual provider endpoint paths use the previous MOSIP eSignet deployment convention and must be checked against DST Dev discovery. The existing database schema and table are unchanged. Keep the database password and signing key local.

After pulling this branch, run `setup-local.cmd --dst-dev` from the project root to update the non-secret eSignet URLs, Client ID, database URL and username in your existing local .env. This preserves the database password and private JWK. The token-match confirmation resets to false when the Client ID changes because the subject mapping must be checked again. The previously working ZIP used a different Client ID. Do not rely on its old .env for DST Dev. Copy the registered DST Dev client's corresponding private JWK to `secrets/client.jwk` and use the DST Dev values in .env.example or the private configuration provided separately. Reusing the original ZIP key works only if the same public key is registered for the DST Dev client. Never commit .env, signing keys, or configuration ZIPs.

The registered callback must be http://localhost:8080/api/auth/callback for local use. For another origin, set APP_ORIGIN and register the matching callback.

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn clean spring-boot:run
```

Open http://localhost:8080. Stop other applications on port 8080 first.

For Windows Command Prompt (CMD), use:

```cmd
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
mvn clean spring-boot:run
```

If sign-in is unavailable, inspect the server startup log for `eSignet sign-in not configured`. Ensure the private key is an existing readable file at the configured path, or provide the private JWK through an environment variable. No credentials are bundled with this public repository.

## Docker

Configure .env and secrets/ before running:

```sh
docker compose up --build -d
docker compose logs -f mosiland-citizen
docker compose down
```

The service uses Java 17 and mounts keys and profile configuration at runtime.

## Build and test

```sh
mvn clean test
mvn -Pproduction clean verify
java -jar target/mosiland-citizen-1.0.0-SNAPSHOT.jar
```

## Structure

- src/main/java/io/mosiland/citizen: application, authentication, security, services and Vaadin UI.
- src/main/resources/META-INF/resources: local illustrations, styles and translations.
- frontend: Vaadin CSS and sign-in component styling.
- profile-config.json: requested claims and display labels.
- src/test: authentication, session, profile and sign-in tests.

No alternate designs, React application, generated build output or private credentials are included.

## Authentication and deployment

The existing authorization-code, PKCE, nonce, consent, token exchange, UserInfo and session flow is retained. The portal displays consented identity information and generates synthetic employment details for demonstration and testing. It must not be used to attest real employment.

Local loopback UserInfo mode (local-backchannel): it trusts the authenticated HTTPS response rather than independently verifying its JWT signature. Shared deployments require strict UserInfo signature verification, trusted signing keys, HTTPS and secure session cookies. Provider-side branding depends on the registered eSignet client.

## Employee registration and existing Employee VC

No changes are required to the use-cases Java entity or PostgreSQL table schema. The portal uses the existing `certify.employee_info` table (as mapped by CredentialEmployeeEntity in use-cases/develop). The existing eSignet client, private key, redirect URI and original animation assets are retained.

1. Keep the working Citizen Portal `.env` and `secrets/client.jwk` (both ignored by Git). For a fresh checkout of this branch, run `setup-local.cmd` (or pass the original ZIP path) to copy them privately. Do not commit signing keys. The supplied demo endpoints and public client ID remain unchanged.
2. Append `EMPLOYEE_DB_URL`, `EMPLOYEE_DB_USERNAME`, `EMPLOYEE_DB_PASSWORD`, `EMPLOYEE_DEMO_MODE=true` and `EMPLOYEE_CERTIFY_SUB_MATCH=true` to the existing .env, **only for a dedicated test database and after confirming the subject mapping**. Set TLS and a scoped DB account. No extra registry or employee configuration file is needed.
3. Sign in with eSignet and consent to share at least name and birthdate (ISO YYYY-MM-DD). The server generates an eight-character random employee ID and randomly chooses a department and compatible designation. Values are read-only and remain stable throughout the authenticated session. Explicitly consent to persistence and select Save employee details. A new login generates a new set of demo details.
4. The portal uses the verified ID-token subject as token_id, never a generated UUID for a lookup token. If the Citizen client and Certify use different partner-specific subject IDs, leave EMPLOYEE_CERTIFY_SUB_MATCH=false until an authorized matching identifier strategy is configured. No database write occurs when demo mode or token-match confirmation is disabled.
5. The portal inserts an ACTIVE EMPLOYEE_ID record in the dedicated test database, or updates the single existing ACTIVE, unexpired record for that token without changing its ID or expiry. Repeat saves in the same session use the same generated values. Duplicate token matches, inactive/deleted/expired records and database errors are rejected. Audit fields record EMPLOYEE_DEMO. Prepared statements and transactions are used.
6. Request the Employee VC in the test Inji Wallet/Web environment. Confirm the Certify data provider lookup and credential template expose employee_id, department and designation. The portal saves test data; it does not issue or sign a VC itself.

**Test only:** Randomly generated employment claims are not evidence of real employment. Do not enable this flow against a production credential database or real employment issuer. The WebSub callback in use-cases can also insert employee records; coordinate test writers to avoid duplicates. The live Certify lookup and database connection must be validated in your own environment.

The application starts without database settings. Save fails closed until the explicit demo/token settings and database connection are configured. Original artifact/service names and all animation assets remain unchanged.
