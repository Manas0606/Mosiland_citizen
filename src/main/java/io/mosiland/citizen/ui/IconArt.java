package io.mosiland.citizen.ui;
import com.vaadin.flow.component.Html;
import java.util.Map;

/** Only developer-authored SVG markup; never insert identity data as HTML. */
public final class IconArt {
    private IconArt(){}
    private static final Map<String,String> PATHS=Map.ofEntries(
        Map.entry("shield","<path d='M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11Z'/><path d='m9 12 2 2 4-4'/>"),
        Map.entry("card","<rect x='2' y='5' width='20' height='14' rx='3'/><circle cx='8' cy='11' r='2'/><path d='M5 16c1-3 5-3 6 0m3-6h5m-5 4h5'/>"),
        Map.entry("clock","<circle cx='12' cy='12' r='9'/><path d='M12 7v5l3 2'/>"),
        Map.entry("lock","<rect x='4' y='10' width='16' height='11' rx='2'/><path d='M8 10V6a4 4 0 0 1 8 0v4m-4 5v2'/>"));
    public static Html icon(String name){return new Html("<span class='inline-icon' aria-hidden='true'><svg viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round'>"+PATHS.getOrDefault(name,PATHS.get("card"))+"</svg></span>");}
}
