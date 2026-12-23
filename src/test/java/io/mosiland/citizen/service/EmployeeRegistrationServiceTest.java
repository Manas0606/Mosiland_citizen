package io.mosiland.citizen.service;

import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.service.EmployeeRegistry.Employment;
import io.mosiland.citizen.service.EmployeeRegistry.Entry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmployeeRegistrationServiceTest {
    private final AuthenticatedIdentity identity=new AuthenticatedIdentity("issuer","client","portal-sub",
            Map.of("name","Example Employee","birthdate","1997-06-12","gender","F","email","employee@example.test",
                    "phone_number","+123456","picture","/9j/AA=="));
    private final Entry entry=new Entry("issuer","client","portal-sub","certify-token","EMP1001","Engineering","Developer");

    @Test void resolvesOnlyExactVerifiedIdentity() {
        assertEquals(entry,EmployeeRegistry.resolve(List.of(entry),identity));
        assertThrows(EmployeeException.class,()->EmployeeRegistry.resolve(List.of(entry),
                new AuthenticatedIdentity("issuer","another-client","portal-sub",identity.profile())));
        assertThrows(EmployeeException.class,()->EmployeeRegistry.resolve(List.of(entry),
                new AuthenticatedIdentity("issuer","client","another-sub",identity.profile())));
        assertThrows(IllegalArgumentException.class,()->EmployeeRegistry.resolve(List.of(entry,entry),identity));
    }
    @Test void combinesVerifiedProfileWithApprovedEmploymentAndCertifyToken() {
        EmployeeRegistry registry=mock(EmployeeRegistry.class);
        EmployeeRepository repo=mock(EmployeeRepository.class);
        when(registry.find(identity)).thenReturn(entry);
        new EmployeeRegistrationService(registry,repo).save(identity,entry.employment(),true);
        var record=EmployeeRegistrationService.buildRecord(identity,entry);
        verify(repo).save(record);
        assertEquals("certify-token",record.tokenId());
        assertEquals("Example Employee",record.fullName());
        assertEquals("1997-06-12",record.dateOfBirth());
        assertEquals("EMP1001",record.employment().employeeId());
        assertEquals("Engineering",record.employment().department());
        assertEquals("Developer",record.employment().designation());
        assertEquals("+123456",record.mobileNumber());
        assertEquals("/9j/AA==",record.face());
    }
    @Test void rejectsMissingConsentOrTamperedEmploymentBeforeWrite() {
        EmployeeRegistry registry=mock(EmployeeRegistry.class);
        EmployeeRepository repo=mock(EmployeeRepository.class);
        when(registry.find(identity)).thenReturn(entry);
        var service=new EmployeeRegistrationService(registry,repo);
        assertThrows(EmployeeException.class,()->service.save(identity,entry.employment(),false));
        assertThrows(EmployeeException.class,()->service.save(null,entry.employment(),true));
        assertThrows(EmployeeException.class,()->service.save(identity,new Employment("EMP1001","Engineering","CEO"),true));
        verifyNoInteractions(repo);
    }
    @Test void rejectsMissingOrInvalidBirthdate() {
        for(Map<String,Object> profile:List.<Map<String,Object>>of(Map.of("name","Example"),Map.of("name","Example","birthdate","not-a-date"))) {
            var invalid=new AuthenticatedIdentity("issuer","client","portal-sub",profile);
            assertThrows(EmployeeException.class,()->EmployeeRegistrationService.buildRecord(invalid,entry));
        }
    }
}
