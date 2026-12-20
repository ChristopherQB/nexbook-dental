package mx.nexbook.dental.identity;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authorization.AuthorizationDecision;

@Configuration
class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, IdentityService identity) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/assets/**", "/error", "/api/csrf",
                        "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/clinics").permitAll()
                .requestMatchers("/api/members", "/api/members/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/dentists", "/api/dentists/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/dentists/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/dentists/**").hasRole("ADMIN")
                .requestMatchers("/api/clinical/**").hasRole("DENTIST")
                .requestMatchers(HttpMethod.GET, "/api/patients", "/api/session", "/api/services").access((authentication, context) ->
                        new AuthorizationDecision(authentication.get().getPrincipal() instanceof ClinicUser user && identity.isActive(user)))
                .requestMatchers("/api/services", "/api/services/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/materials").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/materials/**").hasRole("ADMIN")
                .requestMatchers("/api/reports/**").hasRole("ADMIN")
                .requestMatchers("/api/audit", "/api/audit/**").hasRole("ADMIN")
                .requestMatchers("/api/**").hasAnyRole("ADMIN", "RECEPTION")
                .anyRequest().denyAll())
            .formLogin(form -> form.loginProcessingUrl("/api/login").usernameParameter("email")
                .successHandler((req, res, auth) -> res.setStatus(HttpServletResponse.SC_NO_CONTENT))
                .failureHandler((req, res, error) -> res.setStatus(HttpServletResponse.SC_UNAUTHORIZED)))
            .logout(logout -> logout.logoutUrl("/api/logout").deleteCookies("JSESSIONID")
                .logoutSuccessHandler((req, res, auth) -> res.setStatus(HttpServletResponse.SC_NO_CONTENT)))
            .requestCache(cache -> cache.disable())
            .exceptionHandling(errors -> errors.authenticationEntryPoint(
                (req, res, error) -> res.setStatus(HttpServletResponse.SC_UNAUTHORIZED)))
            .build();
    }
}
