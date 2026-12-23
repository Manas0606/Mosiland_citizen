package io.mosiland.citizen.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.crypto.RSADecrypter;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jwt.*;
import io.mosiland.citizen.config.EsignetConfig;
import io.mosiland.citizen.security.OidcTransaction;
import io.mosiland.citizen.security.AuthenticatedIdentity;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EsignetService {
    private static final Logger log=LoggerFactory.getLogger(EsignetService.class);
    private final EsignetConfig config;
    private final ProfileService profiles;
    private final ObjectMapper mapper;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    public EsignetService(EsignetConfig config,ProfileService profiles,ObjectMapper mapper){this.config=config;this.profiles=profiles;this.mapper=mapper;}
    public Map<String,Object> authorization(OidcTransaction tx,String language){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("authorizeUri",config.authorize());m.put("redirect_uri",config.redirect());m.put("client_id",config.clientId());m.put("scope",config.scope());
        m.put("state",tx.state());m.put("nonce",tx.nonce());m.put("acr_values",config.acr());m.put("claims_locales","en");m.put("ui_locales",language);
        m.put("display","page");m.put("prompt","consent");m.put("claims",profiles.claims(profiles.fields()));
        if(!config.maxAge().isBlank())m.put("max_age",Integer.parseInt(config.maxAge()));
        return m;
    }
    /** Native server-side authorization redirect: no browser SDK or custom JS. */
    public String authorizationUrl(OidcTransaction tx,String language)throws Exception{
        if(!config.configured()||!tx.valid(tx.state()))throw new IllegalStateException("Invalid sign-in transaction");
        Map<String,String> form=new LinkedHashMap<>();
        if(config.par()){
            form.put("client_id",config.clientId());form.put("request_uri",pushedRequest(tx,language));
        }else{
            Map<String,Object> parameters=authorization(tx,language);
            parameters.remove("authorizeUri");
            for(var entry:parameters.entrySet()){
                Object value=entry.getValue();
                form.put(entry.getKey(),value instanceof String str?str:mapper.writeValueAsString(value));
            }
            form.put("response_type","code");form.put("code_challenge",tx.challenge());form.put("code_challenge_method","S256");
        }
        String endpoint=config.authorize();
        return endpoint+(endpoint.contains("?")?"&":"?")+form.entrySet().stream().map(entry->encoded(entry.getKey())+"="+encoded(entry.getValue())).collect(Collectors.joining("&"));
    }
    public String signedAssertion(String audience) throws Exception {
        RSAKey key=readKey(config.signingKey());
        if(!key.isPrivate()||key.getKeyID()==null)throw new SafeFailure("INVALID_RP_SIGNING_KEY");
        Instant now=Instant.now();
        SignedJWT jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
            new JWTClaimsSet.Builder().issuer(config.clientId()).subject(config.clientId()).audience(audience)
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(120))).jwtID(UUID.randomUUID().toString()).build());
        jwt.sign(new RSASSASigner(key));return jwt.serialize();
    }
    private RSAKey readKey(String raw)throws Exception{
        String value=raw.strip();if(!value.startsWith("{"))value=new String(Base64.getDecoder().decode(value),StandardCharsets.UTF_8);
        JWK jwk=mapper.readTree(value).has("keys")?JWKSet.parse(value).getKeys().get(0):JWK.parse(value);
        if(!(jwk instanceof RSAKey rsa))throw new SafeFailure("INVALID_RSA_KEY");
        return rsa;
    }
    private static String encoded(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
    private String request(String url,String form,String token)throws Exception{
        HttpRequest.Builder b=HttpRequest.newBuilder(URI.create(config.trusted(url))).timeout(Duration.ofSeconds(12));
        if(form!=null)b.header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form));else b.GET();
        if(token!=null)b.header("Authorization","Bearer "+token).header("Accept","application/json, application/jwt");
        HttpResponse<String> response=http.send(b.build(),HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()<200||response.statusCode()>=300)throw new SafeFailure("HTTP_"+response.statusCode());
        return response.body();
    }
    private Map<String,Object> json(String raw)throws Exception{return mapper.readValue(raw,new TypeReference<Map<String,Object>>(){});}
    private Map<String,Object> authenticatedForm(String endpoint,String audience,Map<String,String> form)throws Exception{
        form.put("client_assertion_type",config.assertionType());form.put("client_assertion",signedAssertion(audience));
        return json(request(endpoint,form.entrySet().stream().map(e->encoded(e.getKey())+"="+encoded(e.getValue())).collect(Collectors.joining("&")),null));
    }
    public String pushedRequest(OidcTransaction tx,String language)throws Exception{
        if(!config.par())throw new IllegalStateException("PAR disabled");
        Map<String,String> form=new LinkedHashMap<>();
        form.put("response_type","code");form.put("client_id",config.clientId());form.put("redirect_uri",config.redirect());form.put("scope",config.scope());
        form.put("state",tx.state());form.put("nonce",tx.nonce());form.put("code_challenge",tx.challenge());form.put("code_challenge_method","S256");
        form.put("acr_values",config.acr());form.put("claims",mapper.writeValueAsString(profiles.claims(profiles.fields())));
        form.put("claims_locales","en");form.put("ui_locales",language);if(!config.maxAge().isBlank())form.put("max_age",config.maxAge());
        Object uri=authenticatedForm(config.parEndpoint(),config.parAudience(),form).get("request_uri");
        if(!(uri instanceof String s)||s.isBlank())throw new IllegalStateException("Invalid PAR response");return s;
    }
    /** Safe diagnostics: never include token strings, key material, provider response bodies or PII. */
    public static final class AuthenticationFailure extends Exception {
        private final String stage;
        private final String reason;
        public AuthenticationFailure(String stage, String reason) {
            super(stage+" failed ("+reason+").");
            this.stage=stage;this.reason=reason;
        }
        public String stage(){return stage;}
        public String reason(){return reason;}
    }
    static final class SafeFailure extends IllegalStateException {
        SafeFailure(String code){super(code);}
    }
    @FunctionalInterface private interface Operation<T>{T run() throws Exception;}
    private <T> T stage(String name,Operation<T> operation)throws AuthenticationFailure{
        try{return operation.run();}
        catch(Exception e){
            if(e instanceof InterruptedException)Thread.currentThread().interrupt();
            String reason=e instanceof SafeFailure?e.getMessage():e.getClass().getSimpleName();
            throw new AuthenticationFailure(name,reason);
        }
    }
    public AuthenticatedIdentity exchange(OidcTransaction tx,String code)throws AuthenticationFailure{
        Map<String,String> form=new LinkedHashMap<>();
        form.put("grant_type","authorization_code");form.put("code",code);form.put("redirect_uri",config.redirect());
        form.put("client_id",config.clientId());form.put("code_verifier",tx.verifier());
        Map<String,Object> tokens=stage("Token exchange",()->authenticatedForm(config.token(),config.tokenAudience(),form));
        if(!(tokens.get("id_token") instanceof String idToken)||!(tokens.get("access_token") instanceof String accessToken))
            throw new AuthenticationFailure("Token exchange","INCOMPLETE_TOKEN_RESPONSE");
        JWTClaimsSet id=stage("ID token validation",()->{
            JWTClaimsSet validated=verify(idToken,true);
            if(!OidcTransaction.constant(tx.nonce(),validated.getStringClaim("nonce")))throw new SafeFailure("NONCE_MISMATCH");
            String azp=validated.getStringClaim("azp");
            if((validated.getAudience().size()>1||azp!=null)&&!config.clientId().equals(azp))throw new SafeFailure("INVALID_AUTHORIZED_PARTY");
            return validated;
        });
        String raw=stage("UserInfo retrieval",()->request(config.userinfo(),null,accessToken));
        Map<String,Object> info=stage("UserInfo processing",()->decodeBackchannelUserInfo(raw));
        validateSubject(id,info);
        return stage("Profile mapping",()->new AuthenticatedIdentity(id.getIssuer(),config.clientId(),id.getSubject(),profiles.select(info,profiles.fields())));
    }
    static void validateSubject(JWTClaimsSet id,Map<String,Object> info)throws AuthenticationFailure{
        if(id.getSubject()==null||id.getSubject().isBlank()||!id.getSubject().equals(info.get("sub")))
            throw new AuthenticationFailure("UserInfo subject validation","SUBJECT_MISMATCH");
    }
    public JWTClaimsSet verify(String compact,boolean idToken)throws Exception{
        SignedJWT jwt=SignedJWT.parse(compact);
        if(!Set.of(JWSAlgorithm.RS256,JWSAlgorithm.PS256).contains(jwt.getHeader().getAlgorithm()))throw new SafeFailure("UNSUPPORTED_SIGNATURE_ALGORITHM");
        String alternate=idToken?"":config.userinfoJwksFile();
        boolean verified;
        if(!alternate.isBlank()){
            verified=verifySignature(jwt,JWKSet.parse(Files.readString(Path.of(alternate))),false);
        }else{
            verified=verifySignature(jwt,JWKSet.parse(request(config.jwks(),null,null)),idToken);
            // MOSIP's full OAuth JWKS includes IDA / authenticator KYC signing certificates.
            // Only a separately configured, same-origin HTTPS endpoint is trusted;
            // never use a key or a URL embedded in the incoming JWT.
            if(!verified&&!idToken&&!config.userinfoJwksUrl().equals(config.jwks())){
                verified=verifySignature(jwt,JWKSet.parse(request(config.userinfoJwksUrl(),null,null)),false);
            }
        }
        if(!verified)throw new SafeFailure(idToken?"INVALID_ID_TOKEN_SIGNATURE":"INVALID_USERINFO_SIGNATURE");
        JWTClaimsSet claims=jwt.getJWTClaimsSet();
        validateClaims(claims,idToken);
        return claims;
    }
    static boolean verifySignature(SignedJWT jwt,JWKSet keys,boolean strictKid)throws Exception{
        // A kid or certificate thumbprint is a lookup hint, not a trust anchor.
        // Some MOSIP deployments publish a different kid for the same certificate.
        // Try preferred keys first, then other explicitly trusted RSA signing keys.
        List<RSAKey> candidates=new ArrayList<>();
        for(JWK key:keys.getKeys()){
            if(!(key instanceof RSAKey rsa))continue;
            if(strictKid&&jwt.getHeader().getKeyID()!=null&&!jwt.getHeader().getKeyID().equals(key.getKeyID()))continue;
            if(key.getKeyUse()!=null&&!KeyUse.SIGNATURE.equals(key.getKeyUse()))continue;
            if(key.getKeyOperations()!=null&&!key.getKeyOperations().contains(KeyOperation.VERIFY))continue;
            if(key.getAlgorithm()!=null&&!key.getAlgorithm().equals(jwt.getHeader().getAlgorithm()))continue;
            candidates.add(rsa);
        }
        candidates.sort(Comparator.comparing((RSAKey key)->!Objects.equals(jwt.getHeader().getKeyID(),key.getKeyID())));
        for(RSAKey key:candidates){
            if(jwt.verify(new RSASSAVerifier(key.toRSAPublicKey())))return true;
        }
        return false;
    }
    void validateClaims(JWTClaimsSet claims,boolean idToken)throws Exception{
        Instant now=Instant.now();
        boolean legacy=!idToken&&config.legacyUserinfoClaims();
        String issuer=idToken?config.issuer():config.userinfoIssuer();
        String audience=idToken?config.clientId():config.userinfoAudience();
        // The eSignet Java UserInfoResponseHelper signs some legacy KYC payloads
        // as supplied, with no iss/aud. Only permit their absence in compatibility
        // mode; a supplied incorrect issuer/audience is always rejected.
        if((claims.getClaims().containsKey("iss")||!legacy)&&!issuer.equals(claims.getIssuer()))
            throw new SafeFailure("ISSUER_MISMATCH");
        if((claims.getClaims().containsKey("aud")||!legacy)&&!claims.getAudience().contains(audience))
            throw new SafeFailure("AUDIENCE_MISMATCH");
        if(idToken&&(claims.getExpirationTime()==null||claims.getIssueTime()==null||claims.getSubject()==null||claims.getStringClaim("nonce")==null))throw new SafeFailure("MISSING_ID_TOKEN_CLAIMS");
        if(claims.getExpirationTime()!=null&&claims.getExpirationTime().toInstant().isBefore(now.minusSeconds(30)))throw new SafeFailure("EXPIRED_TOKEN");
        if(claims.getNotBeforeTime()!=null&&claims.getNotBeforeTime().toInstant().isAfter(now.plusSeconds(30)))throw new SafeFailure("TOKEN_NOT_ACTIVE");
        if(claims.getIssueTime()!=null&&claims.getIssueTime().toInstant().isAfter(now.plusSeconds(30)))throw new SafeFailure("INVALID_ISSUANCE_TIME");
    }
    // Strict decoder remains available for deployments requiring signed UserInfo.
    public Map<String,Object> decodeUserInfo(String response)throws Exception{
        return decodeUserInfo(response,false);
    }
    // Called only after the server directly retrieves UserInfo from the configured,
    // TLS-validated HTTPS endpoint with the access token from this code exchange.
    // No browser-supplied JWT is accepted here.
    Map<String,Object> decodeBackchannelUserInfo(String response)throws Exception{
        boolean localBackchannelMode=config.localBackchannelUserinfoMode();
        if(localBackchannelMode)log.warn("Local backchannel UserInfo mode: trusting direct authenticated HTTPS response; independent UserInfo JWS verification is not performed");
        return decodeUserInfo(response,localBackchannelMode);
    }
    private Map<String,Object> decodeUserInfo(String response,boolean localBackchannelMode)throws Exception{
        String raw=response.strip();
        if(raw.startsWith("{")){
            Map<String,Object> object=json(raw);
            if(object.containsKey("ciphertext")||"jwe".equalsIgnoreCase(config.responseType())){
                // JOSE JSON serialization: select recipient envelope and reconstruct compact form
                // only where the protected header supplies all algorithm parameters.
                if(object.containsKey("aad")||object.containsKey("unprotected")||!object.containsKey("protected"))throw new SafeFailure("UNSUPPORTED_JWE_JSON_HEADER");
                Object encrypted=object.get("encrypted_key");
                if(object.get("recipients") instanceof List<?> recipients){
                    encrypted=null;
                    String keyId=readKey(config.decryptionKey()).getKeyID();
                    for(Object item:recipients)if(item instanceof Map<?,?> recipient){
                        Object header=recipient.get("header");
                        if(header instanceof Map<?,?> h && !h.isEmpty() && (!h.keySet().equals(Set.of("kid"))||!Objects.equals(h.get("kid"),keyId)))continue;
                        if(recipient.get("encrypted_key") instanceof String s){encrypted=s;break;}
                    }
                } else if(object.get("header") instanceof Map<?,?> h&&!h.isEmpty()){
                    if(!h.keySet().equals(Set.of("kid"))||!Objects.equals(h.get("kid"),readKey(config.decryptionKey()).getKeyID()))throw new SafeFailure("UNSUPPORTED_JWE_RECIPIENT_HEADER");
                }
                if(!(encrypted instanceof String s))throw new SafeFailure("INVALID_JWE_RECIPIENT");
                raw=String.join(".",String.valueOf(object.get("protected")),s,String.valueOf(object.get("iv")),String.valueOf(object.get("ciphertext")),String.valueOf(object.get("tag")));
            }else return object;
        }
        if(raw.split("\\.",-1).length==5){
            JWEObject jwe=JWEObject.parse(raw);
            if(!JWEAlgorithm.RSA_OAEP_256.equals(jwe.getHeader().getAlgorithm())||!Set.of(EncryptionMethod.A256GCM,EncryptionMethod.A128GCM,EncryptionMethod.A256CBC_HS512).contains(jwe.getHeader().getEncryptionMethod()))throw new SafeFailure("UNSUPPORTED_JWE_ENCRYPTION");
            jwe.decrypt(new RSADecrypter(readKey(config.decryptionKey())));raw=jwe.getPayload().toString();
        }else if("jwe".equalsIgnoreCase(config.responseType()))throw new SafeFailure("ENCRYPTED_USERINFO_EXPECTED");
        if(localBackchannelMode){
            // Decode the direct authenticated HTTPS response in local mode.
            // Deliberately selected before verification; never a fallback from
            // an invalid signature in strict mode. ID token validation and
            // mandatory subject matching remain in exchange().
            SignedJWT jwt=SignedJWT.parse(raw);
            if(!Set.of(JWSAlgorithm.RS256,JWSAlgorithm.PS256).contains(jwt.getHeader().getAlgorithm())
                ||jwt.getSignature()==null||jwt.getSignature().toString().isBlank())
                throw new SafeFailure("INVALID_USERINFO_JWS_FORMAT");
            return jwt.getJWTClaimsSet().getClaims();
        }
        return verify(raw,false).getClaims();
    }
}
