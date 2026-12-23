package io.mosiland.citizen.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.mosiland.citizen.security.AuthenticatedIdentity;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Employer-managed, private allowlist. The browser cannot supply the Certify token or attest employment. */
@Service
public class EmployeeRegistry {
    public record Employment(String employeeId, String department, String designation) {
        public Employment {
            employeeId = field(employeeId, 64);
            department = field(department, 128);
            designation = field(designation, 128);
        }
    }
    public record Entry(String issuer, String clientId, String subject, String tokenId,
                        String employeeId, String department, String designation) {
        public Employment employment() { return new Employment(employeeId,department,designation); }
    }

    private final Environment env;
    private final ObjectMapper mapper;
    public EmployeeRegistry(Environment env, ObjectMapper mapper) { this.env=env; this.mapper=mapper; }

    public Entry find(AuthenticatedIdentity identity) {
        if(identity==null) throw new EmployeeException("Sign in again before saving.");
        String filename=env.getProperty("EMPLOYEE_REGISTRY_FILE","").strip();
        if(filename.isEmpty()) throw new EmployeeException("Employee verification is not configured.");
        List<Entry> entries;
        try {
            Path path=Path.of(filename);
            if(!Files.isRegularFile(path)||Files.size(path)>5_000_000) throw new IllegalArgumentException();
            try(var input=Files.newInputStream(path)) {
                entries=mapper.readValue(input,new TypeReference<List<Entry>>(){});
            }
            return resolve(entries,identity);
        } catch(EmployeeException e) { throw e; }
        catch(Exception e) { throw new EmployeeException("Employee verification is unavailable. Contact your administrator."); }
    }

    static Entry resolve(List<Entry> entries, AuthenticatedIdentity identity) {
        if(entries==null) throw new IllegalArgumentException();
        Set<List<String>> subjects=new HashSet<>();
        Set<String> tokens=new HashSet<>(), employeeIds=new HashSet<>();
        Entry match=null;
        for(Entry entry:entries) {
            if(entry==null) throw new IllegalArgumentException();
            field(entry.issuer(),512); field(entry.clientId(),512); field(entry.subject(),512); field(entry.tokenId(),512);
            if(!entry.tokenId().equals(entry.tokenId().strip())) throw new IllegalArgumentException();
            Employment employment=entry.employment();
            if(!subjects.add(List.of(entry.issuer(),entry.clientId(),entry.subject()))
                    ||!tokens.add(entry.tokenId())||!employeeIds.add(employment.employeeId())) throw new IllegalArgumentException();
            if(entry.issuer().equals(identity.issuer())&&entry.clientId().equals(identity.clientId())&&entry.subject().equals(identity.subject()))
                match=entry;
        }
        if(match==null) throw new EmployeeException("No approved employee record found. Contact your employer.");
        return match;
    }

    static String field(String value,int limit) {
        if(value==null||value.isBlank()||value.strip().length()>limit||value.codePoints().anyMatch(Character::isISOControl))
            throw new EmployeeException("Required employee information is missing or invalid.");
        return value.strip();
    }
}
