package io.mosiland.citizen.ui;

import com.vaadin.flow.component.Component;
import io.mosiland.citizen.service.ProfileService;
import java.util.*;
import java.util.function.Function;
import static io.mosiland.citizen.ui.Node.*;

public final class IdentityProfileView extends Node {
    public IdentityProfileView(Map<String,Object> profile,ProfileService profiles,Function<String,String> t){
        super("section","ml-identity");attr("id","identity").attr("aria-label",t.apply("Consented identity details"));
        var fields=profiles.fields();
        String picture=profiles.picture(profile,fields);
        var display=profiles.display(profile,fields);
        long shared=display.stream().filter(f->!f.value().isBlank()).count()+(picture.isBlank()?0:1);
        Component photo=picture.isBlank()?n("div","ml-photo-empty",IconArt.icon("card"),txt("small","",t.apply("No photo shared"))):n("img","").attr("src",picture).attr("alt",t.apply("Your profile photo"));
        Node data=n("dl","ml-data-grid");
        for(int i=0;i<display.size();i++){
            var f=display.get(i);
            Node tile=n("div","ml-data-tile",txt("span","ml-data-index",String.format(Locale.ROOT,"%02d",i+1)),txt("dt","",t.apply(f.label())),txt("dd","",f.value().isBlank()?t.apply("Not shared"):f.value()));
            tile.getStyle().set("--tile-delay",Math.min(i,12)*70+"ms");data.add(tile);
        }
        add(decorative("ml-identity-grid"),n("aside","ml-identity-aside",
            txt("span","ml-identity-label","MOSILAND // IDENTITY"),
            n("div","ml-portrait",decorative("ml-portrait-orbit"),decorative("ml-portrait-orbit ml-portrait-orbit-outer"),n("div","ml-photo",photo),decorative("ml-photo-scan")),
            n("div","ml-profile-status",IconArt.icon("shield"),txt("span","",t.apply("Authenticated session"))),
            n("div","ml-shared-count",txt("strong","",Long.toString(shared)),txt("span","",t.apply("Shared identity fields")))),
            n("div","ml-identity-content",n("div","ml-identity-head",n("div","",txt("span","ml-identity-label",t.apply("YOUR PERSONAL INFORMATION")),txt("h2","",t.apply("Identity profile")),txt("p","",t.apply("Details shared with your consent."))),n("span","ml-secure-pill",IconArt.icon("lock"),txt("span","",t.apply("Secure digital access")))),data));
    }
}
