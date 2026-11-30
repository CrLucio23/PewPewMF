package it.pewpewmf.platform.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        var loginSuccess = new SavedRequestAwareAuthenticationSuccessHandler();
        loginSuccess.setDefaultTargetUrl("/account");
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/favicon.ico").permitAll()
                        .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                        .requestMatchers("/carrello", "/carrello/aggiungi", "/carrello/rimuovi")
                                .access(new WebExpressionAuthorizationManager("!hasRole('ADMIN')"))
                        .requestMatchers("/carrello/**", "/prenotazioni/**")
                                .access(new WebExpressionAuthorizationManager("isAuthenticated() and !hasRole('ADMIN')"))
                        .requestMatchers("/", "/catalogo/**", "/partner/**", "/eventi/**",
                                "/api/attrezzature/**", "/api/soldato/zona/**", "/login", "/registrazione",
                                "/css/**", "/js/**", "/images/**", "/img/**", "/uploads/prodotti/**").permitAll()
                        .requestMatchers("/account/**", "/ticket/**").authenticated()
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").successHandler((request, response, authentication) -> {
                    if (authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
                        new HttpSessionRequestCache().removeRequest(request, response);
                        response.sendRedirect(request.getContextPath() + "/admin");
                    } else {
                        loginSuccess.onAuthenticationSuccess(request, response, authentication);
                    }
                }).permitAll())
                .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/?logout"))
                .build();
    }
}
