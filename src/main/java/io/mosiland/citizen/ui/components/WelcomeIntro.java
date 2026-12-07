package io.mosiland.citizen.ui.components;
import com.vaadin.flow.component.HasComponents;
import io.mosiland.citizen.ui.Node;
import static io.mosiland.citizen.ui.Node.*;

public final class WelcomeIntro extends Node {
    public WelcomeIntro(){
        super("div","ml-intro");
        attr("role","status").attr("aria-label","Welcome to Mosiland Citizen Services");
        add(decorative("ml-intro-ring"),decorative("ml-intro-ring ml-intro-ring-two"),
            n("div","ml-intro-copy",txt("span","","IDENTITY // BEYOND BOUNDARIES"),txt("h2","","WELCOME TO"),txt("strong","","MOSILAND"),txt("small","","CITIZEN SERVICES")),
            button("ml-intro-skip","Skip intro",this::dismiss));
        getElement().addEventListener("animationend",e->{if("mlIntroExit".equals(e.getEventData().getString("event.animationName")))dismiss();}).addEventData("event.animationName");
    }
    private void dismiss(){getParent().ifPresent(parent->{if(parent instanceof HasComponents container)container.remove(this);});}
}
