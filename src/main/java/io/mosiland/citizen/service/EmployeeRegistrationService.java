package io.mosiland.citizen.service;

import io.mosiland.citizen.security.AuthenticatedIdentity;
import io.mosiland.citizen.security.PortalSession.Employment;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.List;
import java.security.SecureRandom;

@Service
public class EmployeeRegistrationService {
    public record Record(String tokenId, String fullName, String dateOfBirth, String gender,
                         String face, String email, String mobileNumber, Employment employment) {}

    // Synthetic departments and compatible designations for local demo/testing only.
    private record Department(String name,List<String> designations) {}
    private static final List<Department> DEPARTMENTS=List.of(
        new Department("Engineering",List.of("Software Engineer","QA Engineer","DevOps Engineer")),
        new Department("Human Resources",List.of("HR Associate","Recruitment Specialist","HR Coordinator")),
        new Department("Finance",List.of("Financial Analyst","Accounts Associate","Finance Coordinator")),
        new Department("Operations",List.of("Operations Analyst","Operations Coordinator","Process Associate")),
        new Department("Marketing",List.of("Marketing Associate","Content Specialist","Brand Coordinator")),
        new Department("IT Support",List.of("Support Engineer","Systems Analyst","IT Coordinator"))
    );
    private static final String ID_CHARACTERS="ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private final SecureRandom random=new SecureRandom();
    private final Environment env;
    private final EmployeeRepository repository;

    public EmployeeRegistrationService(Environment env,EmployeeRepository repository) {
        this.env=env; this.repository=repository;
    }

    /** Generated on successful sign-in; retained server-side for the lifetime of that session. */
    public Employment generateEmployment() {
        StringBuilder id=new StringBuilder(8);
        for(int i=0;i<8;i++)id.append(ID_CHARACTERS.charAt(random.nextInt(ID_CHARACTERS.length())));
        Department department=DEPARTMENTS.get(random.nextInt(DEPARTMENTS.size()));
        String designation=department.designations().get(random.nextInt(department.designations().size()));
        return new Employment(id.toString(),department.name(),designation);
    }

    public String configurationIssue() {
        if(!Boolean.parseBoolean(env.getProperty("EMPLOYEE_DEMO_MODE","false")))
            return "Enable Employee demo mode only against a dedicated test database.";
        if(!Boolean.parseBoolean(env.getProperty("EMPLOYEE_CERTIFY_SUB_MATCH","false")))
            return "Confirm that the eSignet subject matches Certify's employee lookup token before enabling save.";
        return null;
    }

    public void save(AuthenticatedIdentity identity,Employment generated,boolean consent) {
        if(identity==null||generated==null) throw new EmployeeException("Sign in again before saving.");
        if(!consent) throw new EmployeeException("Confirm consent to store your demo employee credential information.");
        String issue=configurationIssue();
        if(issue!=null)throw new EmployeeException(issue);
        // Never generate a random lookup token. Use only the verified eSignet sub after
        // the test administrator confirms that Certify uses the same partner-specific identifier.
        repository.save(buildRecord(identity,generated));
    }

    static Record buildRecord(AuthenticatedIdentity identity,Employment employment) {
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
        return new Record(field(identity.subject(),512),name,dob,optional(profile,"gender",64),face,
                optional(profile,"email",256),first(profile,64,"phone_number","phone"),employment);
    }
    private static String required(Map<String,Object> profile,String key,int limit) {
        String value=optional(profile,key,limit);
        if(value==null) throw new EmployeeException("Share your full name and date of birth from eSignet before saving.");
        return value;
    }
    private static String optional(Map<String,Object> profile,String key,int limit) {
        Object value=profile.get(key);
        if(!(value instanceof String s)||s.isBlank())return null;
        return field(s,limit);
    }
    private static String field(String value,int limit) {
        if(value==null||value.isBlank()||value.length()>limit||value.codePoints().anyMatch(Character::isISOControl))
            throw new EmployeeException("Required employee information is missing or invalid.");
        return value;
    }
    private static String first(Map<String,Object> profile,int limit,String...keys) {
        for(String key:keys){String value=optional(profile,key,limit);if(value!=null)return value;}
        return null;
    }
}
