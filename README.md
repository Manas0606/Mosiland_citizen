# Mosiland Citizen Services

Java 17, Spring Boot and Vaadin Flow portal for consent-based identity verification through eSignet. Includes the selected cosmic design, a three-second welcome intro, six languages and a consented identity profile.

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

The existing authorization-code, PKCE, nonce, consent, token exchange, UserInfo and session flow is retained. The portal displays consented identity information, not independent citizenship or service eligibility certification.

Local loopback UserInfo mode (local-backchannel): it trusts the authenticated HTTPS response rather than independently verifying its JWT signature. Shared deployments require strict UserInfo signature verification, trusted signing keys, HTTPS and secure session cookies. Provider-side branding depends on the registered eSignet client.
