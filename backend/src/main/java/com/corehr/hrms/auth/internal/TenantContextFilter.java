package com.corehr.hrms.auth.internal;

import com.corehr.hrms.platform.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Runs right after Spring Security has verified the JWT. Copies tenant_id from the (now
 * trusted) token into TenantContext for the rest of the request, then always clears it.
 *
 * <p>The tenant comes only from the signed token, never from a header, query parameter or
 * URL, because the client controls those and could simply write another company's ID.
 *
 * <p>Not a @Component on purpose: Spring Boot would otherwise also register it as a plain
 * servlet filter, running it twice and before security.
 */
class TenantContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            String tenantId = jwtAuth.getToken().getClaimAsString(TokenService.TENANT_ID);
            if (tenantId != null) {
                TenantContext.set(UUID.fromString(tenantId));
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear(); // the thread goes back to the pool and may serve another company next
        }
    }
}
