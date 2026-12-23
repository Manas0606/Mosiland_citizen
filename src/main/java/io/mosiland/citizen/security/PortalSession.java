package io.mosiland.citizen.security;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.*;

public final class PortalSession {
    private PortalSession() {}
    private static final String TX="mosiland.tx", PENDING="mosiland.pending", PROFILE="mosiland.identity", EXP="mosiland.exp";
    public record Pending(OidcTransaction transaction,String code) implements java.io.Serializable {}
    public static void start(HttpSession session,OidcTransaction tx){synchronized(session){clear(session);session.setAttribute(TX,tx);}}
    public static boolean callback(HttpSession session,String state,String code){
        synchronized(session){
            Object tx=session.getAttribute(TX);session.removeAttribute(TX);
            if(!(tx instanceof OidcTransaction t)||!t.valid(state)||code==null||code.isBlank()||code.length()>4096)return false;
            session.setAttribute(PENDING,new Pending(t,code));return true;
        }
    }
    public static boolean pending(HttpSession session){return session.getAttribute(PENDING)!=null;}
    public static Pending consume(HttpSession session){
        synchronized(session){Object p=session.getAttribute(PENDING);session.removeAttribute(PENDING);return p instanceof Pending pending && pending.transaction().valid(pending.transaction().state())?pending:null;}
    }
    public static void store(HttpSession session,AuthenticatedIdentity identity){synchronized(session){clear(session);session.setAttribute(PROFILE,Objects.requireNonNull(identity));session.setAttribute(EXP,Instant.now().plusSeconds(1800));}}
    public static AuthenticatedIdentity identity(HttpSession session){
        synchronized(session){
            if(!(session.getAttribute(EXP) instanceof Instant expires)||!Instant.now().isBefore(expires)){clearProfile(session);return null;}
            return session.getAttribute(PROFILE) instanceof AuthenticatedIdentity identity ? identity : null;
        }
    }
    public static Map<String,Object> profile(HttpSession session){
        AuthenticatedIdentity identity=identity(session);
        return identity==null?null:identity.profile();
    }
    private static void clearProfile(HttpSession s){s.removeAttribute(PROFILE);s.removeAttribute(EXP);}
    public static void clear(HttpSession s){synchronized(s){clearProfile(s);s.removeAttribute(TX);s.removeAttribute(PENDING);}}
}
