package io.mosiland.citizen.security;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
class OidcTransactionTest {
    @Test void correctPkceChallenge(){
        var t=new OidcTransaction("s","n","dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk",Instant.now().plusSeconds(600));
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",t.challenge());
    }
    @Test void validatesStateAndExpiry(){
        var t=OidcTransaction.prepare();assertFalse(t.valid(t.state()));
        var active=t.activate();assertTrue(active.valid(active.state()));assertFalse(active.valid("wrong"));
    }
}
