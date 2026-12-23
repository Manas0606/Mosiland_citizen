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
        var s=new MockHttpSession();PortalSession.store(s,new AuthenticatedIdentity("issuer","client","subject",Map.of("name","Demo")),new PortalSession.Employment("ABCD1234","Engineering","Developer"));assertNotNull(PortalSession.profile(s));assertEquals("subject",PortalSession.identity(s).subject());assertFalse(PortalSession.profile(s).containsKey("sub"));assertEquals("ABCD1234",PortalSession.employment(s).employeeId());PortalSession.clear(s);assertNull(PortalSession.profile(s));assertNull(PortalSession.identity(s));assertNull(PortalSession.employment(s));
    }
}
