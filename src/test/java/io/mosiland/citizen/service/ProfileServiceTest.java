package io.mosiland.citizen.service;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ProfileServiceTest{
    final ProfileService service=new ProfileService(new ObjectMapper());
    @Test void onlyConfiguredClaims(){
        var fields=List.of(new ProfileService.Field("name","Full name",true,List.of("given_name"),"text",null));
        var profile=service.select(Map.of("name","Resident","access_token","secret","given_name","Demo","sub","123"),fields);
        assertEquals(Map.of("name","Resident","given_name","Demo"),profile);
        assertEquals("Demo",service.display(profile,fields).get(0).value());
        assertFalse(ProfileService.validClaim("access_token"));
    }
    @Test void requestFalseExcluded(){
        var fields=List.of(new ProfileService.Field("name","Name",true,List.of(),"text",null),new ProfileService.Field("gender","Gender",false,List.of(),"text",false));
        assertEquals(Map.of("userinfo",Map.of("name",Map.of("essential",true)),"id_token",Map.of()),service.claims(fields));
    }
}
