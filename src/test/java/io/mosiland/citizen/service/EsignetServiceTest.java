package io.mosiland.citizen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.SignedJWT;
import io.mosiland.citizen.config.EsignetConfig;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class EsignetServiceTest {
    @TempDir Path folder;
    private MockEnvironment env;
    private EsignetService service;
    private RSAKey key;
    private final String issuer="https://esignet.example/v1/esignet",client="test-client";
    @BeforeEach void setup()throws Exception{
        key=new RSAKeyGenerator(2048).keyID("test-key").generate();
        Path jwks=folder.resolve("public.jwks.json");
        Files.writeString(jwks,new JWKSet(key.toPublicJWK()).toString());
        env=new MockEnvironment().withProperty("ESIGNET_SERVICE_URL",issuer)
            .withProperty("ESIGNET_CLIENT_ID",client)
            .withProperty("ESIGNET_USERINFO_JWKS_FILE",jwks.toString());
        ObjectMapper mapper=new ObjectMapper();
        service=new EsignetService(new EsignetConfig(env),new ProfileService(mapper),mapper);
    }
    private String sign(JWTClaimsSet claims,RSAKey signer)throws Exception{
        SignedJWT jwt=new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signer.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(signer));return jwt.serialize();
    }
    @Test void acceptsVerifiedLegacyUserInfoWithoutIssuerAndAudience()throws Exception{
        String token=sign(new JWTClaimsSet.Builder().subject("subject").claim("name","Demo").build(),key);
        assertEquals("Demo",service.decodeUserInfo(token).get("name"));
    }
    @Test void strictUserInfoRejectsMissingIssuer()throws Exception{
        env.setProperty("ESIGNET_ALLOW_LEGACY_USERINFO_CLAIMS","false");
        var ex=assertThrows(IllegalStateException.class,()->service.decodeUserInfo(sign(new JWTClaimsSet.Builder().subject("subject").build(),key)));
        assertEquals("ISSUER_MISMATCH",ex.getMessage());
    }
    @Test void rejectsIncorrectIssuerEvenInLegacyMode()throws Exception{
        var ex=assertThrows(IllegalStateException.class,()->service.decodeUserInfo(sign(new JWTClaimsSet.Builder().subject("subject").issuer("wrong").build(),key)));
        assertEquals("ISSUER_MISMATCH",ex.getMessage());
    }
    @Test void rejectsIncorrectAudienceEvenInLegacyMode()throws Exception{
        var ex=assertThrows(IllegalStateException.class,()->service.decodeUserInfo(sign(new JWTClaimsSet.Builder().subject("subject").issuer(issuer).audience("wrong").build(),key)));
        assertEquals("AUDIENCE_MISMATCH",ex.getMessage());
    }
    @Test void rejectsUntrustedSignature()throws Exception{
        RSAKey other=new RSAKeyGenerator(2048).keyID("test-key").generate();
        var ex=assertThrows(IllegalStateException.class,()->service.decodeUserInfo(sign(new JWTClaimsSet.Builder().subject("subject").build(),other)));
        assertEquals("INVALID_USERINFO_SIGNATURE",ex.getMessage());
    }
    @Test void acceptsTrustedKycKeyWithDifferentPublishedKid()throws Exception{
        RSAKey published=new RSAKey.Builder(key.toRSAPublicKey()).keyID("published-kid").build();
        String token=sign(new JWTClaimsSet.Builder().subject("subject").build(),key);
        assertTrue(EsignetService.verifySignature(SignedJWT.parse(token),new JWKSet(published),false));
        assertFalse(EsignetService.verifySignature(SignedJWT.parse(token),new JWKSet(published),true));
    }
    @Test void rejectsUntrustedKycKeyEvenWithDifferentKid()throws Exception{
        RSAKey other=new RSAKeyGenerator(2048).keyID("another-key").generate();
        String token=sign(new JWTClaimsSet.Builder().subject("subject").build(),key);
        assertFalse(EsignetService.verifySignature(SignedJWT.parse(token),new JWKSet(other.toPublicJWK()),false));
    }
    @Test void localBackchannelModeDecodesKycSignedByDifferentKey()throws Exception{
        RSAKey kyc=new RSAKeyGenerator(2048).keyID("ida-kyc").generate();
        String token=sign(new JWTClaimsSet.Builder().subject("subject").claim("name","Demo").build(),kyc);
        assertEquals("Demo",service.decodeBackchannelUserInfo(token).get("name"));
        assertThrows(IllegalStateException.class,()->service.decodeUserInfo(token));
    }
    @Test void strictModeDoesNotFallBackToDecoding()throws Exception{
        env.setProperty("ESIGNET_USERINFO_MODE","strict");
        RSAKey kyc=new RSAKeyGenerator(2048).keyID("ida-kyc").generate();
        String token=sign(new JWTClaimsSet.Builder().subject("subject").build(),kyc);
        assertThrows(IllegalStateException.class,()->service.decodeBackchannelUserInfo(token));
    }
    @Test void publicOriginDefaultsToStrictAndCannotEnableDemoMode()throws Exception{
        env.setProperty("APP_ORIGIN","https://portal.example");
        var config=new EsignetConfig(env);
        assertFalse(config.localBackchannelUserinfoMode());
        env.setProperty("ESIGNET_USERINFO_MODE","local-backchannel");
        assertThrows(IllegalArgumentException.class,config::localBackchannelUserinfoMode);
    }
    @Test void localBackchannelModeDecryptsThenDecodesJwe()throws Exception{
        RSAKey encryptionKey=new RSAKeyGenerator(2048).keyID("rp-encryption").generate();
        Path privateKey=folder.resolve("encryption.jwk");
        Files.writeString(privateKey,encryptionKey.toJSONString());
        env.setProperty("ESIGNET_USERINFO_JWK_FILE",privateKey.toString());
        env.setProperty("USERINFO_RESPONSE_TYPE","jwe");
        RSAKey kyc=new RSAKeyGenerator(2048).keyID("ida-kyc").generate();
        String token=sign(new JWTClaimsSet.Builder().subject("subject").claim("name","Demo").build(),kyc);
        JWEObject jwe=new JWEObject(new JWEHeader.Builder(JWEAlgorithm.RSA_OAEP_256,EncryptionMethod.A256GCM).build(),new Payload(token));
        jwe.encrypt(new com.nimbusds.jose.crypto.RSAEncrypter(encryptionKey.toRSAPublicKey()));
        assertEquals("Demo",service.decodeBackchannelUserInfo(jwe.serialize()).get("name"));
        assertThrows(IllegalStateException.class,()->service.decodeBackchannelUserInfo(token));
    }
    @Test void idTokenStillRequiresIssuerAndAudience()throws Exception{
        assertThrows(IllegalStateException.class,()->service.validateClaims(new JWTClaimsSet.Builder().subject("subject").build(),true));
        assertThrows(IllegalStateException.class,()->service.validateClaims(new JWTClaimsSet.Builder().issuer(issuer).subject("subject").build(),true));
        var valid=new JWTClaimsSet.Builder().issuer(issuer).audience(client).subject("subject").claim("nonce","nonce").issueTime(Date.from(Instant.now())).expirationTime(Date.from(Instant.now().plusSeconds(120))).build();
        assertDoesNotThrow(()->service.validateClaims(valid,true));
    }
    @Test void userInfoSubjectMustMatchIdToken(){
        var id=new JWTClaimsSet.Builder().subject("subject").build();
        assertDoesNotThrow(()->EsignetService.validateSubject(id,Map.of("sub","subject")));
        var ex=assertThrows(EsignetService.AuthenticationFailure.class,()->EsignetService.validateSubject(id,Map.of("sub","other")));
        assertEquals("SUBJECT_MISMATCH",ex.reason());
    }
}
