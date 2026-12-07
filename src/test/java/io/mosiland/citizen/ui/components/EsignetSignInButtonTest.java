package io.mosiland.citizen.ui.components;

import com.vaadin.flow.component.html.Image;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class EsignetSignInButtonTest {
    @Test
    void createsReusableButtonWithLogoAndTranslatedLabel() {
        EsignetSignInButton button = new EsignetSignInButton("Sign in with eSignet", () -> {});
        assertEquals("Sign in with eSignet", button.getText());
        Image logo = assertInstanceOf(Image.class, button.getIcon());
        assertEquals("/esignet-logo.png", logo.getSrc());
        assertTrue(button.hasClassName("esignet-sign-in"));
    }

    @Test
    void clickInvokesServerSideAuthorizationAction() {
        AtomicInteger calls = new AtomicInteger();
        EsignetSignInButton button = new EsignetSignInButton("Sign in", calls::incrementAndGet);
        button.click();
        assertEquals(1, calls.get());
    }

    @Test
    void rejectsMissingAuthorizationAction() {
        assertThrows(NullPointerException.class, () -> new EsignetSignInButton("Sign in", null));
    }
}
