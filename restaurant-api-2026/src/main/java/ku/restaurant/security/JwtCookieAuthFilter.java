package ku.restaurant.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import ku.restaurant.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

// Lab 8: reads the JWT from the HttpOnly __Host-token cookie (used by the frontend)
@Component
public class JwtCookieAuthFilter extends AbstractJwtAuthFilter {

    public JwtCookieAuthFilter(JwtUtil jwtUtil,
                               CustomUserDetailsService userDetailsService,
                               @Qualifier("handlerExceptionResolver")
                               HandlerExceptionResolver exceptionResolver) {
        super(jwtUtil, userDetailsService, exceptionResolver);
    }

    @Override
    protected String extractToken(HttpServletRequest request) {
        return extractTokenFromCookie(request);
    }

    public static String extractTokenFromCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (SecurityConfig.AUTH_COOKIE_NAME.equals(cookie.getName()))
                return cookie.getValue();
        }
        return null;
    }
}
