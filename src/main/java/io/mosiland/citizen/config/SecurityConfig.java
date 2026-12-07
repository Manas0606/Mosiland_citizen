package io.mosiland.citizen.config;

import com.vaadin.flow.spring.security.VaadinWebSecurity;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@Configuration
@EnableWebSecurity
public class SecurityConfig extends VaadinWebSecurity {
    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth.requestMatchers(
            "/api/health", "/api/auth/callback", "/api/auth/me",
            "/media/**", "/styles/**", "/locales/**", "/esignet-logo.png").permitAll());
        // Vaadin configures its own internal request and CSRF protection.
        super.configure(http);
    }
}
