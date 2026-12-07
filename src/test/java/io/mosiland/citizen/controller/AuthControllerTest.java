package io.mosiland.citizen.controller;
import io.mosiland.citizen.config.EsignetConfig;
import io.mosiland.citizen.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.junit.jupiter.api.Assertions.*;
class AuthControllerTest {
    private final AuthController controller=new AuthController(new EsignetConfig(new MockEnvironment()));
    @Test void callbackPreservesPendingTransactionAcrossSessionRotation() throws Exception {
        var request=new MockHttpServletRequest();var response=new MockHttpServletResponse();
        var session=request.getSession();var tx=OidcTransaction.prepare().activate();PortalSession.start(session,tx);
        String before=session.getId();controller.callback("code",tx.state(),null,request,response);
        assertEquals("/userprofile",response.getRedirectedUrl());
        assertNotEquals(before,session.getId());assertTrue(PortalSession.pending(session));
        assertEquals("code",PortalSession.consume(session).code());assertNull(PortalSession.consume(session));
    }
    @Test void invalidStateDoesNotAuthenticate() throws Exception {
        var request=new MockHttpServletRequest();var response=new MockHttpServletResponse();
        var session=request.getSession();PortalSession.start(session,OidcTransaction.prepare().activate());
        controller.callback("code","wrong",null,request,response);
        assertEquals("/userprofile?failed=1",response.getRedirectedUrl());assertNull(PortalSession.profile(session));assertFalse(PortalSession.pending(session));
    }
}