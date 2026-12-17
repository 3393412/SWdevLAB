package ku.restaurant.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Homework (Lab 5): log access-control (authorization) failures together with
 * the roles of the user, e.g. a ROLE_USER trying to POST a restaurant.
 * The user gets a generic 403 message; the details go to the log.
 */
@Component
public class AccessDeniedHandlerJwt implements AccessDeniedHandler {

    private static final Logger logger = LoggerFactory.getLogger(AccessDeniedHandlerJwt.class);

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "anonymous";
        Object roles = auth != null ? auth.getAuthorities() : "[]";

        logger.warn("Access denied: user {} with roles {} tried {} {}",
                username, roles, request.getMethod(), request.getRequestURI());

        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Error: Forbidden");
    }
}
