package tz.go.tanroads.billing.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tz.go.tanroads.billing.integration.Secrets;
import tz.go.tanroads.billing.repo.SourceSystemRepository;

/**
 * Authenticates source systems by the X-Api-Key header. The principal name is the system code (e.g. WBMS).
 * Not a Spring bean on purpose, so it only runs inside the integration filter chain.
 */
public class ApiKeyAuthFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Api-Key";
    private final SourceSystemRepository systems;

    public ApiKeyAuthFilter(SourceSystemRepository systems) { this.systems = systems; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER);
        if (key != null && !key.isBlank()) {
            systems.findByApiKeyHash(Secrets.sha256Hex(key.trim()))
                    .filter(s -> s.isActive())
                    .ifPresent(s -> SecurityContextHolder.getContext().setAuthentication(
                            new UsernamePasswordAuthenticationToken(s.getCode(), null,
                                    List.of(new SimpleGrantedAuthority("ROLE_SYSTEM")))));
        }
        chain.doFilter(request, response);
    }
}
