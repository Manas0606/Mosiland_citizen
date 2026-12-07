package io.mosiland.citizen.ui.components;
import io.mosiland.citizen.ui.Node;
import static io.mosiland.citizen.ui.Node.*;

/** Local, decorative interstellar artwork. No identity data or authentication events. */
public final class CosmicScene extends Node {
    public CosmicScene(){
        super("div","ml-cosmos ml-interstellar");
        attr("aria-hidden","true");
        add(decorative("ml-space-depth",image("mosiland-deep-space.svg")),
            decorative("ml-deep-planet",image("mosiland-planet.svg")),
            decorative("ml-space-horizon"),
            decorative("ml-orbit ml-orbit-a",decorative("ml-satellite")),
            decorative("ml-orbit ml-orbit-b",decorative("ml-satellite")),
            decorative("ml-asteroid ml-asteroid-one",image("mosiland-asteroid.svg")),
            decorative("ml-asteroid ml-asteroid-two",image("mosiland-asteroid.svg")),
            decorative("ml-asteroid ml-asteroid-three",image("mosiland-asteroid.svg")),
            decorative("ml-starship",decorative("ml-engine"),image("mosiland-starship.svg")),
            decorative("ml-alien",image("mosiland-alien.svg")),
            decorative("ml-space-spark ml-space-spark-one"),
            decorative("ml-space-spark ml-space-spark-two"),
            decorative("ml-hud ml-hud-top",txt("span","","MOSILAND"),txt("strong","","CITIZEN SERVICES"),decorative("ml-hud-bars",n("i",""),n("i",""),n("i",""),n("i",""),n("i",""))),
            decorative("ml-hud ml-hud-bottom",txt("span","","IDENTITY"),txt("strong","","SECURE CONNECTION"),decorative("ml-hud-wave")),
            decorative("ml-coordinate",txt("span","","✧")));
    }
    private static Node image(String name){
        return n("img","").attr("src","/media/"+name).attr("alt","").attr("draggable","false");
    }
}
