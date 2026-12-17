package ku.restaurant.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ku.restaurant.service.CustomUserDetailsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

/**
 * Shared JWT authentication logic for the Bearer-header filter (Lab 2)
 * and the cookie filter (Lab 8). Subclasses only decide where the token comes from.
 *
 * Homework: instead of catching exceptions and printing them, any exception
 * thrown while validating the token is passed to Spring's HandlerExceptionResolver,
 * which runs the matching @ExceptionHandler in GlobalExceptionHandler.
 * (A filter runs before the DispatcherServlet, so @ControllerAdvice would not
 * see these exceptions otherwise.)
 */
public abstract class AbstractJwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AbstractJwtAuthFilter.class);

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;
    private final HandlerExceptionResolver exceptionResolver;

    protected AbstractJwtAuthFilter(JwtUtil jwtUtil,
                                    CustomUserDetailsService userDetailsService,
                                    HandlerExceptionResolver exceptionResolver) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
        this.exceptionResolver = exceptionResolver;
    }

    /** Return the raw JWT for this request, or null if there is none. */
    protected abstract String extractToken(HttpServletRequest request);

    // /api/auth/** is public (signup, login, google, logout, me).
    // A stale cookie must not stop someone from logging in again;
    // /me and /logout read the cookie themselves.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/api/auth/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String jwt = extractToken(request);

        if (StringUtils.hasText(jwt)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                jwtUtil.validateJwtToken(jwt);
                String username = jwtUtil.getUsernameFromToken(jwt);
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);

                // Homework (Lab 5): access-control log with the caller's roles
                log.debug("Authenticated {} with roles {} for {} {}",
                        username, userDetails.getAuthorities(),
                        request.getMethod(), request.getRequestURI());
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
                if (exceptionResolver.resolveException(request, response, null, e) == null)
                    throw new ServletException(e);
                return;   // the exception handler has written the error response
            }
        }

        filterChain.doFilter(request, response);
    }
}
