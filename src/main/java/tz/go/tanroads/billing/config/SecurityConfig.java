package tz.go.tanroads.billing.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tz.go.tanroads.billing.repo.SourceSystemRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * Form login with two roles for maker-checker:
 * MAKER (revenue officer) creates bills, sub-sources and tariffs; CHECKER (finance) approves, cancels, reconciles.
 * Users are in memory for the prototype; production should use TANROADS' directory (LDAP / SSO).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Machine-to-machine API for source systems such as the weighbridge: API key, no session, no CSRF. */
    @Bean
    @Order(1)
    SecurityFilterChain integrationChain(HttpSecurity http, SourceSystemRepository systems) throws Exception {
        http.securityMatcher("/api/integration/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("SYSTEM"))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new ApiKeyAuthFilter(systems), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null); // load the token on every request so the cookie is always set

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/gepg/callback", "/login", "/error").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.defaultSuccessUrl("/", true).permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers("/api/gepg/callback"))
                .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AntPathRequestMatcher("/api/**")));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService users(PasswordEncoder encoder,
                             @Value("${app.users.maker-password}") String makerPassword,
                             @Value("${app.users.checker-password}") String checkerPassword) {
        return new InMemoryUserDetailsManager(
                User.withUsername("maker").password(encoder.encode(makerPassword)).roles("MAKER").build(),
                User.withUsername("maker2").password(encoder.encode(makerPassword)).roles("MAKER").build(),
                User.withUsername("checker").password(encoder.encode(checkerPassword)).roles("CHECKER").build());
    }
}
