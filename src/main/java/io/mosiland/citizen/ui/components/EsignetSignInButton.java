package io.mosiland.citizen.ui.components;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Image;
import java.util.Objects;

/**
 * Reusable Java Flow relying-party sign-in control. This is not the MOSIP
 * JavaScript SDK. The application supplies a server-side authorization action.
 */
@CssImport("./esignet-sign-in.css")
public final class EsignetSignInButton extends Button {
    public EsignetSignInButton(String label, Runnable signIn) {
        super(Objects.requireNonNull(label, "label"));
        Objects.requireNonNull(signIn, "signIn");
        Image logo = new Image("/esignet-logo.png", "");
        logo.setWidth("32px");
        logo.setHeight("32px");
        logo.getElement().setAttribute("aria-hidden", "true");
        setIcon(logo);
        addClassName("esignet-sign-in");
        setWidthFull();
        setDisableOnClick(true);
        addClickListener(event -> {
            try {
                signIn.run();
            } finally {
                // If authorization cannot navigate away, allow another attempt.
                setEnabled(true);
            }
        });
    }
}
