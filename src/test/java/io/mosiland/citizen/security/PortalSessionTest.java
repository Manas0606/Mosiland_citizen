package io.mosiland.citizen.security;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class PortalSessionTest {
    @Test void consumesAuthorizationOnce(){
        var s=new MockHttpSession();var tx=OidcTransaction.prepare().activate();PortalSession.start(s,tx);
        assertTrue(PortalSession.callback(s,tx.state(),"code"));assertNotNull(PortalSession.consume(s));assertNull(PortalSession.consume(s));
    }
    @Test void rejectsWrongState(){
        var s=new MockHttpSession();var tx=OidcTransaction.prepare().activate();PortalSession.start(s,tx);
        assertFalse(PortalSession.callback(s,"invalid","code"));assertNull(PortalSession.consume(s));
    }
    @Test void clearsProfile(){
        var s=new MockHttpSession();PortalSession.store(s,Map.of("name","Demo"));assertNotNull(PortalSession.profile(s));PortalSession.clear(s);assertNull(PortalSession.profile(s));
    }
}
