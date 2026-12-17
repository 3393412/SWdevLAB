package ku.restaurant.controller;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.HashMap;
import java.util.Map;

/**
 * Lab 4 + Lab 5: one place that turns exceptions into HTTP responses.
 * Clients get short, generic messages; the details go to the log.
 *
 * Homework: the JWT exceptions that used to be caught (and printed) inside
 * JwtUtil / JwtAuthFilter are handled here. The filters pass them in through
 * Spring's HandlerExceptionResolver (see AbstractJwtAuthFilter).
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String UNAUTHORIZED_MESSAGE = "Error: Unauthorized";

    // ---------- Lab 4: input validation ----------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationExceptions(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage()));
        logger.error("JSON Input Error: {}", errors);
        return new ResponseEntity<>(errors, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<String> handleUnreadableJson(HttpMessageNotReadableException ex) {
        logger.error("Malformed JSON request: {}", ex.getMessage());
        return new ResponseEntity<>("Malformed JSON request", HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<String> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        logger.error("Invalid value for parameter '{}': {}", ex.getName(), ex.getValue());
        return new ResponseEntity<>("Invalid value for parameter " + ex.getName(),
                HttpStatus.BAD_REQUEST);
    }

    // Bad pagination parameters, or an empty JWT ("JWT claims string is empty")
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgument(IllegalArgumentException ex) {
        logger.error("Illegal argument: {}", ex.getMessage());
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    // ---------- Lab 4: entities ----------

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<String> handleEntityNotFoundExceptions(EntityNotFoundException ex) {
        logger.error("Entity not found: {}", ex.getMessage());
        return new ResponseEntity<>(ex.getMessage(), HttpStatus.NOT_FOUND);
    }

    // Restaurant name or username already exists
    @ExceptionHandler(EntityExistsException.class)
    public ResponseEntity<String> handleEntityExistsExceptions(EntityExistsException ex) {
        logger.error("Entity already exists: {}", ex.getMessage());
        return new ResponseEntity<>("Error: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    // Unique constraint hit by two requests at the same time
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<String> handleDataIntegrity(DataIntegrityViolationException ex) {
        logger.error("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        return new ResponseEntity<>("Error: data conflicts with an existing record",
                HttpStatus.BAD_REQUEST);
    }

    // ---------- Lab 4: login ----------

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<String> handleBadCredentialsExceptions(BadCredentialsException ex) {
        // Details (wrong username vs. wrong password) are logged by AuthenticationEventListener
        return new ResponseEntity<>("Invalid username or password", HttpStatus.UNAUTHORIZED);
    }

    // Valid JWT, but its user no longer exists
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<String> handleUsernameNotFound(UsernameNotFoundException ex) {
        logger.warn("JWT user not found: {}", ex.getMessage());
        return new ResponseEntity<>(UNAUTHORIZED_MESSAGE, HttpStatus.UNAUTHORIZED);
    }

    // ---------- Homework: former catch clauses of JwtUtil / JwtAuthFilter ----------

    @ExceptionHandler(io.jsonwebtoken.security.SecurityException.class)
    public ResponseEntity<String> handleJwtSignature(io.jsonwebtoken.security.SecurityException ex) {
        logger.warn("Invalid JWT signature: {}", ex.getMessage());
        return new ResponseEntity<>(UNAUTHORIZED_MESSAGE, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(MalformedJwtException.class)
    public ResponseEntity<String> handleMalformedJwt(MalformedJwtException ex) {
        logger.warn("Invalid JWT token: {}", ex.getMessage());
        return new ResponseEntity<>(UNAUTHORIZED_MESSAGE, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<String> handleExpiredJwt(ExpiredJwtException ex) {
        logger.warn("JWT token is expired: {}", ex.getMessage());
        return new ResponseEntity<>("Error: Token expired, please log in again",
                HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(UnsupportedJwtException.class)
    public ResponseEntity<String> handleUnsupportedJwt(UnsupportedJwtException ex) {
        logger.warn("JWT token is unsupported: {}", ex.getMessage());
        return new ResponseEntity<>(UNAUTHORIZED_MESSAGE, HttpStatus.UNAUTHORIZED);
    }

    // Any other JWT problem, e.g. a token revoked at logout
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<String> handleJwtException(JwtException ex) {
        logger.warn("JWT error: {}", ex.getMessage());
        return new ResponseEntity<>(UNAUTHORIZED_MESSAGE, HttpStatus.UNAUTHORIZED);
    }

    // ---------- Everything else ----------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleOtherExceptions(Exception ex) {
        // Spring's own web exceptions (404 no route, 405 wrong method, ...) keep their status
        if (ex instanceof ErrorResponse errorResponse) {
            logger.warn("Request error {}: {}", errorResponse.getStatusCode(), ex.getMessage());
            return ResponseEntity.status(errorResponse.getStatusCode())
                    .body(errorResponse.getBody().getTitle());
        }
        // Full stack trace in the log, generic message for the client
        logger.error("Unexpected error", ex);
        return new ResponseEntity<>("Internal server error", HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
