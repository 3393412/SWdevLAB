package ku.restaurant.security;

import jakarta.servlet.http.HttpServletRequest;
import ku.restaurant.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

// Lab 2: reads the JWT from "Authorization: Bearer <token>" (handy for Postman)
@Component
public class JwtAuthFilter extends AbstractJwtAuthFilter {

    public JwtAuthFilter(JwtUtil jwtUtil,
                         CustomUserDetailsService userDetailsService,
                         @Qualifier("handlerExceptionResolver")
                         HandlerExceptionResolver exceptionResolver) {
        super(jwtUtil, userDetailsService, exceptionResolver);
    }

    @Override
    protected String extractToken(HttpServletRequest request) {
        final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer "))
            return authHeader.substring(7);
        return null;
    }
}
