package io.mosiland.citizen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProfileService {
    public record Field(String claim, String label, boolean essential, List<String> aliases, String type, Boolean request) {
        public Field { aliases = aliases == null ? List.of() : List.copyOf(aliases); type = type == null ? "text" : type; }
    }
    public record ProfileConfig(List<Field> fields) {}
    public record DisplayField(String label, String value) {}
    private static final Set<String> BLOCKED = Set.of("__proto__", "constructor", "prototype", "access_token", "id_token", "refresh_token", "client_assertion", "code", "state", "nonce", "sub", "iss", "aud", "exp", "iat", "nbf", "jti", "sid", "at_hash", "c_hash", "verified_claims");
    private static final List<String> ADDRESS = List.of("formatted","street_address","addressLine1","addressLine2","addressLine3","locality","city","province","region","postalCode","postal_code","country");
    private final ObjectMapper mapper;
    public ProfileService(ObjectMapper mapper) { this.mapper=mapper; }
    public static boolean validClaim(String key) { return key!=null && key.matches("[A-Za-z][A-Za-z0-9_.:#-]{0,100}") && !BLOCKED.contains(key); }
    public List<Field> fields() {
        String external=System.getenv().getOrDefault("PROFILE_CONFIG_FILE","profile-config.json");
        try (InputStream in=Files.isRegularFile(Path.of(external)) ? Files.newInputStream(Path.of(external)) : getClass().getResourceAsStream("/profile-config.json")) {
            List<Field> fields=mapper.readValue(in,ProfileConfig.class).fields();
            Set<String> seen=new HashSet<>();
            if(fields==null||fields.size()>80) throw new IllegalArgumentException();
            for(Field f:fields) if(!validClaim(f.claim())||!seen.add(f.claim())||f.label()==null||f.label().isBlank()||f.label().length()>160||
                    !Set.of("text","picture","address").contains(f.type())||!f.aliases().stream().allMatch(ProfileService::validClaim)) throw new IllegalArgumentException();
            return fields;
        } catch(Exception e) { throw new IllegalStateException("Invalid profile configuration",e); }
    }
    public Map<String,Object> claims(List<Field> fields) {
        Map<String,Object> requested=new LinkedHashMap<>();
        for(Field f:fields) if(!Boolean.FALSE.equals(f.request())) requested.put(f.claim(),Map.of("essential",f.essential()));
        return Map.of("userinfo",requested,"id_token",Map.of());
    }
    public Map<String,Object> select(Map<String,Object> info,List<Field> fields) {
        Map<String,Object> values=new HashMap<>(info), result=new LinkedHashMap<>();
        if(info.get("verified_claims") instanceof List<?> list) for(Object entry:list)
            if(entry instanceof Map<?,?> e && e.get("claims") instanceof Map<?,?> claims)
                claims.forEach((k,v)->{if(k instanceof String key && validClaim(key)&&v!=null) values.put(key,v);});
        for(Field f:fields) {
            List<String> keys=new ArrayList<>(); keys.add(f.claim()); keys.addAll(f.aliases());
            for(String k:keys) {
                if(!validClaim(k)) continue;
                Object v=values.get(k);
                if("address".equals(f.type()) && v instanceof Map<?,?> m) {
                    Map<String,String> address=new LinkedHashMap<>();
                    for(String a:ADDRESS) if(m.get(a) instanceof String s && s.length()<=4096) address.put(a,s);
                    result.put(k,address);
                } else if(v instanceof String s && s.length()<=("picture".equals(f.type())?3500000:"address".equals(f.type())?8192:4096)) result.put(k,s);
                else if("text".equals(f.type()) && !k.endsWith("_verified") && (v instanceof Number || v instanceof Boolean)) result.put(k,v);
                else if("text".equals(f.type()) && v instanceof List<?> l && l.size()<=50 && l.stream().allMatch(x->x instanceof String s && s.length()<=4096)) result.put(k,l);
            }
        }
        return result;
    }
    public List<DisplayField> display(Map<String,Object> profile,List<Field> fields) {
        List<DisplayField> result=new ArrayList<>();
        for(Field f:fields) if(!"picture".equals(f.type())) {
            List<String> keys=new ArrayList<>(f.aliases());keys.add(f.claim());String value="";
            for(String key:keys) {
                Object v=profile.get(key);
                if(key.endsWith("_verified")&&!(v instanceof String)) continue;
                value="address".equals(f.type())?address(v):text(v);
                if(!value.isBlank())break;
            }
            result.add(new DisplayField(f.label(),value));
        }
        return result;
    }
    public String picture(Map<String,Object> profile,List<Field> fields) {
        return fields.stream().filter(f->"picture".equals(f.type())).findFirst().map(f->pictureSource(profile.get(f.claim()))).orElse("");
    }
    public static String pictureSource(Object value) {
        if(!(value instanceof String s))return "";
        if(s.matches("(?is)^data:image/(jpeg|jpg|png|webp|gif);base64,[A-Za-z0-9+/=\\r\\n]+$"))return s;
        if(s.matches("^/9j/[A-Za-z0-9+/=]+$"))return "data:image/jpeg;base64,"+s;
        if(s.matches("^iVBORw0KGgo[A-Za-z0-9+/=]+$"))return "data:image/png;base64,"+s;
        return "";
    }
    private String text(Object v) {
        if(v instanceof String s)return s.strip();
        if(v instanceof Number||v instanceof Boolean)return v.toString();
        if(v instanceof List<?> l)return l.stream().map(this::text).filter(s->!s.isBlank()).collect(Collectors.joining(", "));
        return "";
    }
    private String address(Object value) {
        if(value instanceof String s)return s;
        if(!(value instanceof Map<?,?> m))return "";
        String formatted=text(m.get("formatted"));
        return !formatted.isBlank()?formatted:ADDRESS.stream().skip(1).map(k->text(m.get(k))).filter(s->!s.isBlank()).distinct().collect(Collectors.joining(", "));
    }
}
