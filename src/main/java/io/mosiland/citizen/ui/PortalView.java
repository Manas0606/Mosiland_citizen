package io.mosiland.citizen.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.*;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.*;
import com.vaadin.flow.server.VaadinServletRequest;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import io.mosiland.citizen.config.EsignetConfig;
import io.mosiland.citizen.security.*;
import io.mosiland.citizen.service.*;
import io.mosiland.citizen.ui.components.EsignetSignInButton;
import io.mosiland.citizen.ui.components.WelcomeIntro;
import io.mosiland.citizen.ui.components.CosmicScene;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;
import static io.mosiland.citizen.ui.Node.*;

@Route("")
@RouteAlias("userprofile")
@PageTitle("Mosiland Employee Portal | Employee Credential")
@AnonymousAllowed
@StyleSheet("/styles/mosiland.css")
@StyleSheet("/styles/mosiland-interstellar.css")
@CssImport("./mosiland-vaadin.css")
@NpmPackage(value="@fontsource/space-grotesk",version="5.3.0")
@NpmPackage(value="@fontsource/barlow-condensed",version="5.3.0")
public class PortalView extends Div implements BeforeEnterObserver {
    private static final Logger log=LoggerFactory.getLogger(PortalView.class);
    private static final String INTRO_STORAGE_KEY="mosiland:welcome:design02";
    private final EsignetConfig config;
    private final EsignetService esignet;
    private final ProfileService profiles;
    private final LanguageService languages;
    private final EmployeeRegistrationService employees;
    private String language="en", screen="landing";
    private boolean introChecked;
    private com.vaadin.flow.shared.Registration finishPoll;
    private HttpSession session(){return VaadinServletRequest.getCurrent().getSession();}
    public PortalView(EsignetConfig config,EsignetService esignet,ProfileService profiles,LanguageService languages,EmployeeRegistrationService employees){
        this.config=config;this.esignet=esignet;this.profiles=profiles;this.languages=languages;this.employees=employees;setId("mosiland");
        addAttachListener(e->{var expiry=e.getUI().addPollListener(p->{if("profile".equals(screen)&&PortalSession.profile(session())==null)render();});
            addDetachListener(d->{expiry.remove();if(finishPoll!=null){finishPoll.remove();finishPoll=null;}});});
    }
    private String t(String key){return languages.text(language,key);}
    @Override public void beforeEnter(BeforeEnterEvent event){
        if(!event.getLocation().getPath().isEmpty())suppressWelcomeIntro();
        var s=session();Object lang=s.getAttribute("mosiland.lang");if(lang instanceof String value&&languages.languages().containsKey(value))language=value;
        if(event.getLocation().getQueryParameters().getParameters().containsKey("failed"))renderError("Invalid or expired sign-in request. Please sign in again.");
        else if(PortalSession.pending(s)){screen="loading";renderLoading();}
        else render();
        if(!"loading".equals(screen))UI.getCurrent().setPollInterval(30000);
    }
    private void render(){Map<String,Object> profile=PortalSession.profile(session());if(profile==null){screen="landing";renderLanding();}else{screen="profile";renderDashboard(profile);}}
    private Node kicker(String text){return n("div","ml-kicker",decorative("ml-signal"),txt("span","",t(text)));}
    private Node mark(){return n("span","ml-mark",decorative("ml-mark-ring"),decorative("ml-mark-core")).attr("aria-hidden","true");}
    private Node shell(boolean logged){
        removeAll();getElement().setAttribute("lang",language);getElement().setAttribute("dir","ar".equals(language)?"rtl":"ltr");UI.getCurrent().setLocale(Locale.forLanguageTag(language));
        add(decorative("ml-universe",decorative("ml-stars ml-stars-near"),decorative("ml-stars ml-stars-far"),decorative("ml-nebula"),decorative("ml-grid")));
        Node brand=n("a","ml-brand",mark(),n("span","",txt("strong","","MOSILAND"),txt("small","",t("EMPLOYEE PORTAL")))).attr("href","/").attr("aria-label","Mosiland");
        Node nav=n("nav","ml-nav");
        if(logged)nav.add(link("",t("Identity profile"),"#identity"),link("",t("Employment details"),"#employment"),link("",t("Privacy"),"#privacy"));
        else nav.add(link("",t("Explore"),"#explore"),link("",t("How it works"),"#how"));
        Node select=n("select","ml-language").attr("aria-label",t("Language"));
        languages.languages().forEach((code,label)->{Node option=txt("option","",label).attr("value",code);if(code.equals(language))option.attr("selected","selected");select.add(option);});
        select.getElement().addEventListener("change",event->{String lang=event.getEventData().getString("event.target.value");if(languages.languages().containsKey(lang)){language=lang;session().setAttribute("mosiland.lang",lang);if(!"loading".equals(screen))render();}}).addEventData("event.target.value");
        if("loading".equals(screen))select.attr("disabled","disabled");nav.add(select);
        if(logged)nav.add(button("ml-secondary ml-logout",t("Sign out"),()->{PortalSession.clear(session());session().invalidate();UI.getCurrent().getPage().setLocation("/");}));
        add(n("header","ml-header",brand,nav));
        Node main=n("main","ml-main");add(main);
        add(n("footer","ml-footer",n("span","ml-footer-brand",mark(),txt("span","","MOSILAND / EMPLOYEE PORTAL")),txt("span","",t("Your identity. Your consent.")),n("span","",IconArt.icon("lock"),txt("span","",t("Secure digital access")))));
        return main;
    }
    private Node planet(){
        return new CosmicScene();
    }
    private Node accessPanel(){
        Node mount=n("div","ml-login").attr("id","sign-in-with-esignet").attr("aria-label",t("Secure sign-in"));
        if(config.configured())mount.add(new EsignetSignInButton(t("Sign in with eSignet"),this::startSignIn));
        else mount.add(txt("p","ml-config-message",t("Secure sign-in is not configured on the server.")));
        return n("section","ml-access",decorative("ml-panel-edge"),n("div","ml-access-copy",kicker("SECURE ACCESS"),txt("h2","",t("Your identity is your key.")),txt("p","",t("Verify your identity with consent. Your credentials stay with your identity provider."))),
            n("div","ml-access-seal",decorative("ml-seal-ring"),decorative("ml-seal-ring ml-seal-ring-outer"),n("span","ml-seal-core",IconArt.icon("shield"))),
            n("div","ml-access-action",mount,n("small","",IconArt.icon("lock"),txt("span","",t("Consent-based authentication · No portal password"))))).attr("id","signin");
    }
    private Node feature(String number,String icon,String title,String body){
        return n("article","ml-feature",decorative("ml-feature-grid"),n("div","ml-feature-top",n("span","ml-feature-icon",IconArt.icon(icon)),txt("span","ml-index",number)),txt("h3","",t(title)),txt("p","",t(body)),decorative("ml-feature-line"));
    }
    private void renderLanding(){
        Node main=shell(false);
        main.add(n("section","ml-hero",
            n("div","ml-hero-copy",kicker("MOSILAND / EMPLOYEE PORTAL"),
                n("h1","ml-headline",txt("span","",t("YOUR IDENTITY.")),txt("span","ml-gradient",t("YOUR")),txt("span","ml-outline",t("UNIVERSE."))),
                txt("p","ml-lead",t("Verify your identity to access Mosiland employee services. One secure sign-in, with your consent at the center.")),
                n("div","ml-actions",link("ml-primary",t("Verify your identity"),"#signin"),link("ml-secondary",t("Explore the gateway"),"#explore")),
                n("div","ml-trust",IconArt.icon("shield"),txt("span","",t("Secure digital access")),txt("span","ml-trust-dot","✦"),IconArt.icon("lock"),txt("span","",t("Consent-based authentication")))),
            planet(),decorative("ml-hero-coordinates",txt("span","","M O S I L A N D"),txt("span","","SCROLL TO DISCOVER ↓"))));
        main.add(n("div","ml-ribbon",txt("span","","DIGITAL TRUST"),txt("i","","✧"),txt("span","","IDENTITY WITHOUT BOUNDARIES"),txt("i","","✧"),txt("span","","YOUR DATA. YOUR CONSENT."),txt("i","","✧")).attr("aria-hidden","true"));
        main.add(accessPanel());
        main.add(n("section","ml-section",kicker("THE GATEWAY"),n("h2","ml-section-title",txt("span","",t("One identity.")),txt("span","ml-gradient",t("Infinite possibilities."))),
            txt("p","ml-section-lead",t("Verify your identity, review your generated employment details and register for a demo Employee VC.")),
            n("div","ml-feature-grid-layout",
                feature("01","shield","Identity verification","Authenticate with your identity provider."),
                feature("02","lock","Consent first","Review and approve the information you choose to share."),
                feature("03","card","Identity profile","Review your personal information and generated demo employment details."))).attr("id","explore"));
        main.add(n("section","ml-transmission",
            decorative("ml-transmission-planet",n("img","").attr("src","/media/mosiland-deep-space.svg").attr("alt","")),
            decorative("ml-transmission-craft",n("img","").attr("src","/media/mosiland-starship.svg").attr("alt","")),
            decorative("ml-transmission-orbit"),n("div","ml-transmission-copy",kicker("THE NEXT DIMENSION"),txt("h2","",t("Your identity. A world of possibilities.")),txt("p","",t("Connect to employee services using your digital identity. You stay in control of the information you share.")),link("ml-primary",t("Enter the gateway"),"#signin"))));
        main.add(n("section","ml-section ml-process",kicker("HOW IT WORKS"),txt("h2","ml-section-title",t("Three steps to connect.")),
            n("div","ml-process-grid",
                feature("01","shield","Sign in","Use eSignet to authenticate."),
                feature("02","lock","Provide consent","Choose the information to share."),
                feature("03","card","Employment details","Review and save your details for Employee VC issuance."))).attr("id","how"));
        showWelcomeIntro();
    }
    private void showWelcomeIntro(){
        if(introChecked)return;
        introChecked=true;
        // sessionStorage is scoped to the browser tab, unlike the HTTP session.
        // The only browser expression here checks/sets this non-sensitive flag.
        getElement().executeJs("""
            try {
                if (window.sessionStorage.getItem($0) === 'seen') return false;
                window.sessionStorage.setItem($0, 'seen');
                return !window.matchMedia('(prefers-reduced-motion: reduce)').matches;
            } catch (e) { return false; }
            """,INTRO_STORAGE_KEY).then(Boolean.class,show->{
                if(Boolean.TRUE.equals(show)&&"landing".equals(screen)&&getUI().isPresent()){
                    add(new WelcomeIntro());
                }
            });
    }
    private void suppressWelcomeIntro(){
        introChecked=true;
        getElement().executeJs("""
            try { window.sessionStorage.setItem($0, 'seen'); } catch (e) {}
            """,INTRO_STORAGE_KEY);
    }
    private void startSignIn(){
        try{
            if(!"landing".equals(screen)||!config.configured())throw new IllegalStateException("Start a new sign-in");
            OidcTransaction tx=OidcTransaction.prepare().activate();
            String url=esignet.authorizationUrl(tx,language);
            PortalSession.start(session(),tx);
            UI.getCurrent().getPage().setLocation(url);
        }catch(Exception e){
            log.warn("eSignet authorization setup failed: {}",e.getClass().getSimpleName());
            renderError("Authorization setup failed. Please sign in again.");
        }
    }

    private void renderLoading(){
        Node main=shell(false);
        main.add(n("section","ml-loading",planet(),n("div","ml-loading-card",kicker("SECURE CONNECTION"),decorative("ml-loading-orbit",decorative("ml-loading-dot"),n("span","ml-loading-core",IconArt.icon("lock"))),txt("h2","",t("Completing secure sign-in…")),txt("p","",t("Verifying your identity")),decorative("ml-progress",n("i","")))).attr("role","status").attr("aria-busy","true"));
        UI ui=UI.getCurrent();
        if(finishPoll!=null)finishPoll.remove();
        finishPoll=ui.addPollListener(event->{finishPoll.remove();finishPoll=null;ui.setPollInterval(30000);finish();});
        ui.setPollInterval(500);
    }
    private void finish(){
        if(!"loading".equals(screen))return;PortalSession.Pending pending=PortalSession.consume(session());
        if(pending==null){renderError("Invalid or expired sign-in request.");return;}
        AuthenticatedIdentity identity;
        try{
            identity=esignet.exchange(pending.transaction(),pending.code());
        }catch(EsignetService.AuthenticationFailure e){
            PortalSession.clear(session());
            log.warn("eSignet exchange failed: stage={}, reason={}",e.stage(),e.reason());
            renderError(e.getMessage()+" Please sign in again.");
            return;
        }catch(RuntimeException e){
            PortalSession.clear(session());
            log.warn("eSignet exchange failed: stage=Authentication setup, reason={}",e.getClass().getSimpleName());
            renderError("Authentication setup failed. Please sign in again.");
            return;
        }
        try{
            // The servlet callback has already rotated the session ID.
            PortalSession.store(session(),identity,employees.generateEmployment());
        }catch(RuntimeException e){
            PortalSession.clear(session());
            log.warn("eSignet exchange failed: stage=Session initialization, reason={}",e.getClass().getSimpleName());
            renderError("Session initialization failed. Please sign in again.");
            return;
        }
        try{
            screen="profile";renderDashboard(identity.profile());
            log.info("eSignet authentication completed; identity profile rendered");
        }catch(RuntimeException e){
            PortalSession.clear(session());
            log.warn("eSignet exchange failed: stage=Identity profile rendering, reason={}",e.getClass().getSimpleName());
            renderError("Identity profile rendering failed. Please sign in again.");
        }
    }

    private void renderError(String message){
        screen="error";Node main=shell(false);
        main.add(n("section","ml-error",n("div","ml-error-icon",IconArt.icon("shield")),kicker("CONNECTION INTERRUPTED"),txt("h2","",t("Sign-in could not be completed")),txt("p","",t(message)).attr("role","alert"),link("ml-primary",t("Return to sign-in"),"/")));
    }
    private void renderDashboard(Map<String,Object> profile){
        suppressWelcomeIntro();Node main=shell(true);
        String name=Objects.toString(profile.getOrDefault("given_name",profile.getOrDefault("name",t("Employee"))));
        main.add(n("section","ml-dashboard-heading",n("div","",kicker("EMPLOYEE PORTAL / IDENTITY"),n("h1","",txt("span","",t("Hello,")+" "),txt("span","ml-gradient",name+".")),txt("p","",t("Your consented identity profile is ready."))),
            n("div","ml-session-badge",decorative("ml-session-light"),txt("span","",t("Authenticated session")))));
        main.add(new IdentityProfileView(profile,profiles,this::t));
        main.add(new EmployeeDetailsView(PortalSession.identity(session()),this::session,employees,this::t));
        main.add(n("section","ml-section ml-privacy",kicker("PRIVACY & CONTROL"),txt("h2","ml-section-title",t("Your identity. Your consent.")),
            n("div","ml-feature-grid-layout",
                feature("01","lock","Consent first","Your information is stored for credential issuance only when you confirm consent and save."),
                feature("02","clock","Session protection","Your sign-in session expires; saved employee records remain in the credential database."),
                feature("03","shield","Sign out securely","End the portal session when you are finished."))).attr("id","privacy"));
    }
}
