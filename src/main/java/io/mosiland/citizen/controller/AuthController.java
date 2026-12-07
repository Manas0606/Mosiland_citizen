package io.mosiland.citizen.controller;

import io.mosiland.citizen.config.EsignetConfig;
import io.mosiland.citizen.security.PortalSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.io.IOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
public class AuthController {
    private static final Logger log=LoggerFactory.getLogger(AuthController.class);
    private final EsignetConfig config;
    public AuthController(EsignetConfig config){this.config=config;}
    @GetMapping("/api/health")
    public Map<String,Object> health(){return Map.of("status","UP");}
    @GetMapping("/api/auth/me")
    public ResponseEntity<?> me(HttpServletRequest request){
        var session=request.getSession(false);
        var profile=session==null?null:PortalSession.profile(session);
        Map<String,Object> result=new java.util.LinkedHashMap<>();result.put("configured",config.configured());result.put("profile",profile);
        return ResponseEntity.ok().header("Cache-Control","no-store").body(result);
    }
    @GetMapping("/api/auth/callback")
    public void callback(@RequestParam(required=false) String code,@RequestParam(required=false) String state,
                         @RequestParam(required=false) String error,HttpServletRequest request,HttpServletResponse response)throws IOException{
        response.setHeader("Cache-Control","no-store");response.setHeader("Referrer-Policy","no-referrer");
        var session=request.getSession(false);
        boolean ok=error==null&&session!=null&&PortalSession.callback(session,state,code);
        if(ok){
            try{request.changeSessionId();log.info("eSignet callback validated; authorization exchange pending");}
            catch(RuntimeException e){ok=false;PortalSession.clear(session);log.warn("eSignet session rotation failed: {}",e.getClass().getSimpleName());}
        }else{
            if(session!=null)PortalSession.clear(session);
            log.warn("eSignet callback rejected: providerError={}, sessionPresent={}",error!=null,session!=null);
        }
        response.sendRedirect(ok?"/userprofile":"/userprofile?failed=1");
    }
}
