package io.mosiland.citizen.ui;
import com.vaadin.flow.component.*;
import com.vaadin.flow.dom.Element;

/** Native HTML components managed by Vaadin Flow, not a separate JS application. */
public class Node extends Component implements HasComponents,HasStyle,HasText {
    public Node(String tag,String css,Component... children){super(new Element(tag));if(css!=null&&!css.isBlank())setClassName(css);add(children);}
    public Node text(String value){setText(value);return this;}
    public Node attr(String key,String value){getElement().setAttribute(key,value);return this;}
    public Node click(Runnable action){getElement().addEventListener("click",e->action.run());return this;}
    public static Node n(String tag,String css,Component... children){return new Node(tag,css,children);}
    public static Node txt(String tag,String css,String value){return n(tag,css).text(value);}
    public static Node link(String css,String text,String href){return txt("a",css,text).attr("href",href);}
    public static Node button(String css,String text,Runnable action){return txt("button",css,text).attr("type","button").click(action);}
    public static Node decorative(String css,Component... children){return n("div",css,children).attr("aria-hidden","true");}
}
