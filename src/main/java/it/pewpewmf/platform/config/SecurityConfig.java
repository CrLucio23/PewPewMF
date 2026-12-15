package it.pewpewmf.platform.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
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
                        .requestMatchers("/admin").hasAnyRole("ADMIN", "SUPPORTO", "ORGANIZZATORE")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/carrello", "/carrello/**", "/prenotazioni", "/prenotazioni/**", "/account", "/account/**")
                                .hasRole("CLIENTE")
                        .requestMatchers("/ticket/nuovo").hasRole("CLIENTE")
                        .requestMatchers("/ticket", "/ticket/**").hasAnyRole("CLIENTE", "ADMIN", "SUPPORTO")
                        .requestMatchers("/", "/catalogo/**", "/partner/**", "/eventi/**",
                                "/api/attrezzature/**", "/api/soldato/zona/**", "/login", "/registrazione",
                                "/css/**", "/js/**", "/images/**", "/img/**", "/uploads/prodotti/**").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").successHandler((request, response, authentication) -> {
                    if (authentication.getAuthorities().stream().anyMatch(a ->
                            java.util.Set.of("ROLE_ADMIN", "ROLE_SUPPORTO", "ROLE_ORGANIZZATORE").contains(a.getAuthority()))) {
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
                        if (auth != null && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                            var utente = utenti.findByUsername(auth.getName()).orElse(null);
                            if (utente == null || utente.isBloccato()) {
                                new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
                                        .logout(request, response, auth);
                                response.sendRedirect(request.getContextPath() + "/login?blocked");
                                return;
                            }
                            var authorities = java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                    "ROLE_" + utente.getRuolo().name()));
                            if (!auth.getAuthorities().equals(authorities)) {
                                var aggiornato = org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                                        .authenticated(auth.getPrincipal(), auth.getCredentials(), authorities);
                                aggiornato.setDetails(auth.getDetails());
                                var context = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext();
                                context.setAuthentication(aggiornato);
                                org.springframework.security.core.context.SecurityContextHolder.setContext(context);
                                new org.springframework.security.web.context.HttpSessionSecurityContextRepository()
                                        .saveContext(context, request, response);
                            }
                        }
                        chain.doFilter(request, response);
                    }
                }, org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
                .build();
    }
}
