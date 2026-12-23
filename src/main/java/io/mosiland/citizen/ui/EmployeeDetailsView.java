package io.mosiland.citizen.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.TextField;
import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.security.PortalSession;
import io.mosiland.citizen.service.EmployeeException;
import io.mosiland.citizen.security.PortalSession.Employment;
import io.mosiland.citizen.service.EmployeeRegistrationService;
import jakarta.servlet.http.HttpSession;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import static io.mosiland.citizen.ui.Node.*;

/** New form uses the existing portal's panel, grid, button and typography classes. */
public final class EmployeeDetailsView extends Node {
    public EmployeeDetailsView(AuthenticatedIdentity identity, Supplier<HttpSession> session,
                               EmployeeRegistrationService service, Function<String,String> t) {
        super("section","ml-section");attr("id","employment");
        TextField employeeId=field(t.apply("Employee ID"),64);
        TextField department=field(t.apply("Department"),128);
        TextField designation=field(t.apply("Designation"),128);
        Checkbox consent=new Checkbox(t.apply("I consent to storing my identity and generated employment details for demo Employee VC issuance."));
        consent.getStyle().set("color","#e4f4ff");
        Node status=txt("p","", "").attr("role","status").attr("aria-live","polite");
        Employment generated=PortalSession.employment(session.get());
        String issue=service.configurationIssue();
        boolean eligible=generated!=null&&issue==null;
        if(generated!=null) {
            employeeId.setValue(generated.employeeId());
            department.setValue(generated.department());
            designation.setValue(generated.designation());
        }
        if(issue!=null)status.text(t.apply(issue));
        Node save=button("ml-primary",t.apply("Save employee details"),()->{
            try {
                AuthenticatedIdentity current=PortalSession.identity(session.get());
                if(current==null||!Objects.equals(current,identity))
                    throw new EmployeeException("Sign in again before saving.");
                Employment currentEmployment=PortalSession.employment(session.get());
                if(!Objects.equals(currentEmployment,generated))throw new EmployeeException("Sign in again before saving.");
                service.save(current,currentEmployment,consent.getValue());
                status.text(t.apply("Demo employee record saved. You can now request the test Employee VC in Inji."));
            } catch(EmployeeException e) {
                status.text(t.apply(e.getMessage()));
            } catch(RuntimeException e) {
                status.text(t.apply("Employee information could not be saved. Contact your administrator."));
            }
        });
        if(!eligible)save.getElement().setAttribute("disabled",true);
        add(txt("h2","ml-section-title",t.apply("Employment details")),
            txt("p","ml-section-lead",t.apply("These employment details are generated randomly for testing, not verified employment. Save them with your consented identity.")),
            n("div","ml-data-grid",n("div","ml-data-tile",employeeId),n("div","ml-data-tile",department),n("div","ml-data-tile",designation)),
            n("div","ml-actions",consent),n("div","ml-actions",save),status);
    }

    private static TextField field(String label,int max) {
        TextField input=new TextField(label);
        input.setWidthFull();input.setReadOnly(true);input.setMaxLength(max);
        input.getStyle().set("--lumo-body-text-color","#f0f7ff")
                .set("--lumo-secondary-text-color","#bcd5f4")
                .set("--lumo-contrast-10pct","#16253e");
        return input;
    }
}
