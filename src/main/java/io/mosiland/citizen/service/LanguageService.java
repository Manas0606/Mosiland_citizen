package io.mosiland.citizen.service;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import java.io.InputStream;
import java.util.*;

@Service
public class LanguageService {
    private final Map<String,String> languages;
    private final Map<String,Map<String,String>> translations=new HashMap<>();
    public LanguageService(ObjectMapper mapper)throws Exception{
        try(InputStream input=getClass().getResourceAsStream("/META-INF/resources/locales/default.json")){
            languages=mapper.readValue(mapper.readTree(input).get("languages").traverse(mapper),new TypeReference<LinkedHashMap<String,String>>(){});
        }
        for(String code:languages.keySet())try(InputStream input=getClass().getResourceAsStream("/META-INF/resources/locales/"+code+".json")){
            translations.put(code,mapper.readValue(input,new TypeReference<Map<String,String>>(){}));
        }
    }
    public Map<String,String> languages(){return Collections.unmodifiableMap(languages);}
    public String text(String code,String key){return translations.getOrDefault(code,Map.of()).getOrDefault(key,key);}
}
