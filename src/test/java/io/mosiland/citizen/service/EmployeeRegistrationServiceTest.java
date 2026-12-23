package io.mosiland.citizen.service;

import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.security.PortalSession.Employment;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeeRegistrationServiceTest {
    private final AuthenticatedIdentity identity=new AuthenticatedIdentity("issuer","client","portal-sub",
            Map.of("name","Example Employee","birthdate","1997-06-12","gender","F","email","employee@example.test",
                    "phone_number","+123456","picture","/9j/AA=="));
    private final Employment employment=new Employment("ABCD1234","Engineering","Developer");

    private MockEnvironment enabled() {
        return new MockEnvironment().withProperty("EMPLOYEE_DEMO_MODE","true")
                .withProperty("EMPLOYEE_CERTIFY_SUB_MATCH","true");
    }

    @Test void generatesVariableEmployeeIdsDepartmentsAndDesignations() {
        var service=new EmployeeRegistrationService(enabled(),mock(EmployeeRepository.class));
        Set<String> ids=new HashSet<>(), departments=new HashSet<>(), designations=new HashSet<>();
        for(int i=0;i<100;i++) {
            var generated=service.generateEmployment();
            assertTrue(generated.employeeId().matches("[A-Z0-9]{8}"));
            ids.add(generated.employeeId()); departments.add(generated.department()); designations.add(generated.designation());
        }
        assertTrue(ids.size()>95);
        assertTrue(departments.size()>1);
        assertTrue(designations.size()>1);
    }
    @Test void combinesVerifiedProfileAndGeneratedEmploymentWithVerifiedSubject() {
        EmployeeRepository repo=mock(EmployeeRepository.class);
        new EmployeeRegistrationService(enabled(),repo).save(identity,employment,true);
        var record=EmployeeRegistrationService.buildRecord(identity,employment);
        verify(repo).save(record);
        assertEquals("portal-sub",record.tokenId());
        assertEquals("Example Employee",record.fullName());
        assertEquals("1997-06-12",record.dateOfBirth());
        assertEquals(employment,record.employment());
        assertEquals("+123456",record.mobileNumber());
        assertEquals("/9j/AA==",record.face());
    }
    @Test void rejectsMissingConsentOrUnconfirmedDemoConfigurationBeforeWrite() {
        EmployeeRepository repo=mock(EmployeeRepository.class);
        var service=new EmployeeRegistrationService(enabled(),repo);
        assertThrows(EmployeeException.class,()->service.save(identity,employment,false));
        assertThrows(EmployeeException.class,()->service.save(null,employment,true));
        assertThrows(EmployeeException.class,()->service.save(identity,null,true));
        assertThrows(EmployeeException.class,()->new EmployeeRegistrationService(new MockEnvironment(),repo).save(identity,employment,true));
        assertThrows(EmployeeException.class,()->new EmployeeRegistrationService(new MockEnvironment()
                .withProperty("EMPLOYEE_DEMO_MODE","true"),repo).save(identity,employment,true));
        verifyNoInteractions(repo);
    }
    @Test void rejectsMissingOrInvalidBirthdate() {
        for(Map<String,Object> profile:List.<Map<String,Object>>of(Map.of("name","Example"),Map.of("name","Example","birthdate","not-a-date"))) {
            var invalid=new AuthenticatedIdentity("issuer","client","portal-sub",profile);
            assertThrows(EmployeeException.class,()->EmployeeRegistrationService.buildRecord(invalid,employment));
        }
    }
}
