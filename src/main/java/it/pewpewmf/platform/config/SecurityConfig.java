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
    public SecurityFilterChain securityFilterChain(HttpSecurity http, it.pewpewmf.platform.repository.UtenteRepository utenti) throws Exception {
        var loginSuccess = new SavedRequestAwareAuthenticationSuccessHandler();
        loginSuccess.setDefaultTargetUrl("/account");
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/favicon.ico").permitAll()
                        .requestMatchers("/admin/utenti/**", "/admin/partners/**").hasRole("ADMIN")
                        .requestMatchers("/admin/prodotti/**", "/admin/ordini/**").hasAnyRole("ADMIN", "SUPPORTO")
                        .requestMatchers("/admin/eventi/**").hasAnyRole("ADMIN", "ORGANIZZATORE")
                        .requestMatchers("/admin", "/admin/**").hasAnyRole("ADMIN", "SUPPORTO", "ORGANIZZATORE")
                        .requestMatchers("/carrello", "/carrello/aggiungi", "/carrello/aggiorna", "/carrello/rimuovi")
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
                .addFilterAfter(new org.springframework.web.filter.OncePerRequestFilter() {
                    @Override
                    protected void doFilterInternal(jakarta.servlet.http.HttpServletRequest request,
                            jakarta.servlet.http.HttpServletResponse response, jakarta.servlet.FilterChain chain)
                            throws java.io.IOException, jakarta.servlet.ServletException {
                        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                        if (auth != null && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)
                                && utenti.findByUsername(auth.getName()).map(u -> u.isBloccato()).orElse(true)) {
                            new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
                                    .logout(request, response, auth);
                            response.sendRedirect(request.getContextPath() + "/login?blocked");
                            return;
                        }
                        chain.doFilter(request, response);
                    }
                }, org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
                .build();
    }
}
