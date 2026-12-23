package io.mosiland.citizen.service;

import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.service.EmployeeRegistry.Employment;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;

@Service
public class EmployeeRegistrationService {
    public record Record(String tokenId, String fullName, String dateOfBirth, String gender,
                         String face, String email, String mobileNumber, Employment employment) {}

    private final EmployeeRegistry registry;
    private final EmployeeRepository repository;
    public EmployeeRegistrationService(EmployeeRegistry registry, EmployeeRepository repository) {
        this.registry=registry; this.repository=repository;
    }
    public Employment approvedDetails(AuthenticatedIdentity identity) {
        return registry.find(identity).employment();
    }
    public void save(AuthenticatedIdentity identity, Employment submitted, boolean consent) {
        if(identity==null) throw new EmployeeException("Sign in again before saving.");
        if(!consent) throw new EmployeeException("Confirm consent to store your employee credential information.");
        // Re-read employer approval at the time of saving; never trust a stale form or a browser token.
        var entry=registry.find(identity);
        if(!entry.employment().equals(submitted)) throw new EmployeeException("Employment details do not match your employer's approved record.");
        repository.save(buildRecord(identity,entry));
    }

    static Record buildRecord(AuthenticatedIdentity identity, EmployeeRegistry.Entry entry) {
        Map<String,Object> profile=identity.profile();
        String name=required(profile,"name",256);
        String dob=required(profile,"birthdate",32);
        try {
            LocalDate parsed=LocalDate.parse(dob);
            if(parsed.isAfter(LocalDate.now())||parsed.getYear()<1)throw new DateTimeParseException("Invalid birthday",dob,0);
            dob=parsed.toString();
        } catch(DateTimeParseException e) { throw new EmployeeException("Share a valid date of birth from eSignet before saving."); }
        String picture=ProfileService.pictureSource(profile.get("picture"));
        String face=picture.isEmpty()?null:picture.substring(picture.indexOf(',')+1).replaceAll("\\s","");
        return new Record(entry.tokenId(),name,dob,optional(profile,"gender",64),face,
                optional(profile,"email",256),first(profile,64,"phone_number","phone"),entry.employment());
    }
    private static String required(Map<String,Object> profile,String key,int limit) {
        String value=optional(profile,key,limit);
        if(value==null) throw new EmployeeException("Share your full name and date of birth from eSignet before saving.");
        return value;
    }
    private static String optional(Map<String,Object> profile,String key,int limit) {
        Object value=profile.get(key);
        if(!(value instanceof String s)||s.isBlank())return null;
        return EmployeeRegistry.field(s,limit);
    }
    private static String first(Map<String,Object> profile,int limit,String...keys) {
        for(String key:keys){String value=optional(profile,key,limit);if(value!=null)return value;}
        return null;
    }
}
