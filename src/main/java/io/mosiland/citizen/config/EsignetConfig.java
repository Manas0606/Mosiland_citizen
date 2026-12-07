package io.mosiland.citizen.config;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class EsignetConfig {
    private final Environment env;
    public EsignetConfig(Environment env) { this.env = env; }

    private String value(String key, String fallback) {
        String v = env.getProperty(key);
        if (v == null || v.isBlank()) return fallback;
        v = v.strip();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) v = v.substring(1, v.length()-1);
        return v;
    }
    public String service() { return value("ESIGNET_SERVICE_URL", "https://esignet.mosip-demo.mosip.net/v1/esignet").replaceAll("/+$", ""); }
    public String authorize() { return trusted(value("ESIGNET_AUTHORIZE_URI", "https://esignet.mosip-demo.mosip.net/authorize")); }
    public String token() { return trusted(value("ESIGNET_TOKEN_ENDPOINT", service()+"/oauth/v2/token")); }
    public String userinfo() { return trusted(value("ESIGNET_USERINFO_ENDPOINT", service()+"/oidc/userinfo")); }
    public String jwks() { return trusted(value("ESIGNET_JWKS_URL", "https://esignet.mosip-demo.mosip.net/.well-known/jwks.json")); }
    public String parEndpoint() { return trusted(value("ESIGNET_PAR_ENDPOINT", service()+"/oauth/par")); }
    public String tokenAudience() { return value("ESIGNET_AUD_URL", token()); }
    public String parAudience() { return value("ESIGNET_PAR_AUD_URL", parEndpoint()); }
    public String issuer() { return value("ESIGNET_TOKEN_ISSUER", service()); }
    // UserInfo may be a signed KYC payload from an integrated identity system.
    public String userinfoIssuer() { return value("ESIGNET_USERINFO_ISSUER", issuer()); }
    public String userinfoAudience() { return value("ESIGNET_USERINFO_AUDIENCE", clientId()); }
    public boolean legacyUserinfoClaims() { return Boolean.parseBoolean(value("ESIGNET_ALLOW_LEGACY_USERINFO_CLAIMS", "true")); }
    /**
     * Local demonstration parity with Health Services: trust the authenticated
     * HTTPS UserInfo response, not an independently verified UserInfo JWS.
     * Non-loopback deployments must use strict signature verification.
     */
    public boolean healthPortalUserinfoMode() {
        URI app = URI.create(origin());
        boolean local = "http".equalsIgnoreCase(app.getScheme())
            && ("localhost".equalsIgnoreCase(app.getHost()) || "127.0.0.1".equals(app.getHost()) || "[::1]".equals(app.getHost()))
            && app.getUserInfo()==null && app.getQuery()==null && app.getFragment()==null;
        String mode = value("ESIGNET_USERINFO_MODE", local ? "health-portal" : "strict");
        if ("strict".equalsIgnoreCase(mode)) return false;
        if ("health-portal".equalsIgnoreCase(mode) && local) return true;
        throw new IllegalArgumentException("Invalid UserInfo mode for application origin");
    }
    public String userinfoJwksFile() { return value("ESIGNET_USERINFO_JWKS_FILE", ""); }
    public String userinfoJwksUrl() { return trusted(value("ESIGNET_USERINFO_JWKS_URL", service()+"/oauth/.well-known/jwks.json")); }
    public String clientId() { return value("ESIGNET_CLIENT_ID", "1IQWpkTghWJkAMXnwX3AYiUmFYA20wdw-CnRICPW1uI"); }
    public String scope() { return value("ESIGNET_SCOPE", "openid profile"); }
    public String acr() { return value("ESIGNET_ACR", "mosip:idp:acr:linked-wallet mosip:idp:acr:biometrics mosip:idp:acr:generated-code"); }
    public String origin() { return value("APP_ORIGIN", "http://localhost:8080").replaceAll("/+$", ""); }
    public String redirect() { return origin()+"/api/auth/callback"; }
    public boolean par() { return Boolean.parseBoolean(value("ESIGNET_USE_PAR", "false")); }
    public String maxAge() { return value("MAX_AGE", ""); }
    public String responseType() { return value("USERINFO_RESPONSE_TYPE", "auto"); }
    public String assertionType() { return value("CLIENT_ASSERTION_TYPE", "urn:ietf:params:oauth:client-assertion-type:jwt-bearer"); }
    public String signingKey() throws Exception {
        String json = value("ESIGNET_PRIVATE_JWK", value("CLIENT_PRIVATE_KEY", ""));
        return json.isEmpty() ? Files.readString(Path.of(value("ESIGNET_PRIVATE_JWK_FILE", "./secrets/client.jwk"))) : json;
    }
    public String decryptionKey() throws Exception {
        String json = value("ESIGNET_USERINFO_JWK", value("JWE_USERINFO_PRIVATE_KEY", ""));
        return json.isEmpty() ? Files.readString(Path.of(value("ESIGNET_USERINFO_JWK_FILE", "./secrets/userinfo.jwk"))) : json;
    }
    public boolean configured() {
        return !clientId().isBlank() && (!value("ESIGNET_PRIVATE_JWK", value("CLIENT_PRIVATE_KEY", "")).isBlank()
            || Files.isReadable(Path.of(value("ESIGNET_PRIVATE_JWK_FILE", "./secrets/client.jwk"))));
    }
    public String trusted(String value) {
        URI url = URI.create(value), base = URI.create(service());
        int port = url.getPort() == -1 ? 443 : url.getPort();
        int basePort = base.getPort() == -1 ? 443 : base.getPort();
        if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost()==null ||
            !url.getHost().equalsIgnoreCase(base.getHost()) || port != basePort || url.getUserInfo()!=null || url.getFragment()!=null)
            throw new IllegalArgumentException("Untrusted identity provider endpoint");
        return url.toString();
    }
}
