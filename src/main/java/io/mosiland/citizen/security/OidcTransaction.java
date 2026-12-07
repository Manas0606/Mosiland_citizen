package io.mosiland.citizen.security;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

public record OidcTransaction(String state,String nonce,String verifier,Instant expiresAt) implements java.io.Serializable {
    private static final SecureRandom RNG=new SecureRandom();
    public static String random() { byte[] b=new byte[32];RNG.nextBytes(b);return HexFormat.of().formatHex(b); }
    public static OidcTransaction prepare() { return new OidcTransaction(random(),random(),random(),Instant.EPOCH); }
    public OidcTransaction activate() { return new OidcTransaction(state,nonce,verifier,Instant.now().plusSeconds(600)); }
    public String challenge() {
        try { return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII))); }
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public boolean valid(String candidate) { return candidate!=null && Instant.now().isBefore(expiresAt) && constant(state,candidate); }
    public static boolean constant(String a,String b) { return a!=null && b!=null && MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8)); }
}
