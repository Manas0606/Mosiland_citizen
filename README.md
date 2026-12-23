# Mosiland Employee Portal

Java 17, Spring Boot and Vaadin Flow portal for consent-based identity verification through eSignet. Includes the selected cosmic design, a three-second welcome intro, six languages and a consented identity profile. The Employee Portal adds a verified employment registration form and writes to the existing Inji Certify employee table.

## Local setup

Requires JDK 17, Maven 3.9+, Node.js 22 for the Vaadin build, access to eSignet and a registered relying-party client. Copy .env.example to .env and configure the client ID, provider endpoints and signing JWK (default secrets/client.jwk). If migrating an existing working portal, copy its actual .env and secrets directory instead. On Windows, run `setup-local.cmd "C:\path\to\working-portal"` from this repository. This copies configuration and its matching key files locally as one setup operation. If local configuration or a secrets directory already exists, it asks before replacing matching files. A source with the default key but no .env can also be copied; ensure the registered client configuration matches. If a key is configured outside the source secrets directory, make sure the configured path remains accessible. Relative paths outside secrets/ may need updating after migration. The helper never prints credentials or commits files. The example file is not loaded as runtime configuration. Never commit real credentials.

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

The existing authorization-code, PKCE, nonce, consent, token exchange, UserInfo and session flow is retained. The portal displays consented identity information and requires an employer-approved record before saving an Employee VC request.

Local loopback UserInfo mode (local-backchannel): it trusts the authenticated HTTPS response rather than independently verifying its JWT signature. Shared deployments require strict UserInfo signature verification, trusted signing keys, HTTPS and secure session cookies. Provider-side branding depends on the registered eSignet client.

## Employee registration and existing Employee VC

No changes are required to the use-cases Java entity or PostgreSQL table schema. The portal uses the existing `certify.employee_info` table (as mapped by CredentialEmployeeEntity in use-cases/develop). The existing eSignet client, private key, redirect URI and original animation assets are retained.

1. In your existing local `.env`, set `EMPLOYEE_DB_URL`, `EMPLOYEE_DB_USERNAME`, `EMPLOYEE_DB_PASSWORD` and `EMPLOYEE_REGISTRY_FILE` (see .env.example). Use a scoped DB account and TLS for remote databases. Verify the actual database schema, lengths and constraints against your environment before use.
2. Privately copy `employee-registry.example.json` into `secrets/employee-registry.json`. An authorized employer administrator must populate approved employee ID, department, and designation, and bind them to the verified eSignet issuer, portal client ID and subject. The tokenId must be the actual lookup token for the existing Employee VC in Certify. The eSignet subject may be the same token **only if confirmed**; different partners can produce different subjects. Obtain the mapping from the authorized identity/issuer administration, not a browser-submitted identifier, name or email. Do not commit actual entries or keys. The example placeholders are not usable.
3. Sign in with eSignet and consent to share at least name and birthdate (ISO YYYY-MM-DD). Review the three employment fields, explicitly consent to database storage, then click Save employee details. The form checks values against the private employer registry again at save time. An unapproved identity, missing consent, invalid data or missing configuration never writes to the issuance table. Optional identity values are saved only when shared; existing values are preserved on update if absent.
4. The portal inserts an ACTIVE EMPLOYEE_ID record with a UUID row ID and one-year expiry for a new token, or updates the single existing ACTIVE, unexpired record for that token without changing its original ID, issuance, or expiry. Duplicate token matches, inactive/deleted/expired records and database errors are rejected. All writes use prepared statements and transactions. No UIN, raw ID/access token or client private key is stored in the employee table.
5. Request the existing Employee VC in Inji Wallet/Web with the existing issuer configuration. Confirm the Certify data provider query matches token_id and reads employee_id, department, designation and status/expiry. Confirm its credential template and display mapping expose the desired fields. The portal saves the data; it does not issue or sign a VC itself.

**Operational prerequisites:** The WebSub callback in use-cases can also insert employee records. The portal serializes its own concurrent writes per token, but cannot control other writers. Ensure the existing WebSub flow does not independently insert conflicting records for portal-enrolled identities; monitor for duplicates and have an authorized administrator resolve them. The registry is an employer-maintained file, not a self-attestation mechanism or employer admin UI. Remove entries when employment ends and separately revoke/deactivate issued credentials according to the existing issuer's process. Exact Certify lookup configuration and live deployment need to be verified using your environment.

The application can still start without database or registry setup, but registration fails closed. Original artifact and service names are intentionally retained for backwards-compatible build and deployment commands.
