package io.mosiland.citizen.ui;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.textfield.TextField;
import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.security.PortalSession;
import io.mosiland.citizen.service.EmployeeException;
import io.mosiland.citizen.service.EmployeeRegistry.Employment;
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
        Checkbox consent=new Checkbox(t.apply("I consent to storing my identity and employment details for Employee VC issuance."));
        consent.getStyle().set("color","#e4f4ff");
        Node status=txt("p","", "").attr("role","status").attr("aria-live","polite");
        boolean eligible=false;
        try {
            Employment approved=service.approvedDetails(identity);
            employeeId.setValue(approved.employeeId());
            department.setValue(approved.department());
            designation.setValue(approved.designation());
            eligible=true;
        } catch(EmployeeException e) {
            status.text(t.apply(e.getMessage()));
        }
        Node save=button("ml-primary",t.apply("Save employee details"),()->{
            try {
                AuthenticatedIdentity current=PortalSession.identity(session.get());
                if(current==null||!Objects.equals(current,identity))
                    throw new EmployeeException("Sign in again before saving.");
                service.save(current,new Employment(employeeId.getValue(),department.getValue(),designation.getValue()),consent.getValue());
                status.text(t.apply("Employee record saved. You can now request your Employee VC in Inji."));
            } catch(EmployeeException e) {
                status.text(t.apply(e.getMessage()));
            } catch(RuntimeException e) {
                status.text(t.apply("Employee information could not be saved. Contact your administrator."));
            }
        });
        if(!eligible)save.getElement().setAttribute("disabled",true);
        add(txt("h2","ml-section-title",t.apply("Employment details")),
            txt("p","ml-section-lead",t.apply("Review your employer-approved details and save them with your verified identity.")),
            n("div","ml-data-grid",n("div","ml-data-tile",employeeId),n("div","ml-data-tile",department),n("div","ml-data-tile",designation)),
            n("div","ml-actions",consent),n("div","ml-actions",save),status);
    }

    private static TextField field(String label,int max) {
        TextField input=new TextField(label);
        input.setWidthFull();input.setRequiredIndicatorVisible(true);input.setMaxLength(max);
        input.getStyle().set("--lumo-body-text-color","#f0f7ff")
                .set("--lumo-secondary-text-color","#bcd5f4")
                .set("--lumo-contrast-10pct","#16253e");
        return input;
    }
}
