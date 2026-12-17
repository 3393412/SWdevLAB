package ku.restaurant.controller;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ku.restaurant.dto.GoogleAuthRequest;
import ku.restaurant.dto.LoginRequest;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.dto.UserInfoResponse;
import ku.restaurant.entity.User;
import ku.restaurant.security.JwtCookieAuthFilter;
import ku.restaurant.security.JwtUtil;
import ku.restaurant.security.SecurityConfig;
import ku.restaurant.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthenticationController {

    private static final Logger logger = LoggerFactory.getLogger(AuthenticationController.class);

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtils;

    @Value("${google.clientId}")
    private String googleClientId;

    @Value("${jwt.expiration}")
    private long jwtExpirationMs;

    private GoogleIdTokenVerifier googleVerifier;

    @Autowired
    public AuthenticationController(UserService userService,
                                    AuthenticationManager authenticationManager,
                                    JwtUtil jwtUtils) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
    }

    // The verifier caches Google's public keys, so build it once
    @PostConstruct
    public void init() {
        googleVerifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                new GsonFactory()
        ).setAudience(Collections.singletonList(googleClientId))
         .build();
    }

    // Lab 8: the JWT goes into an HttpOnly cookie instead of the response body.
    // Wrong username/password -> BadCredentialsException -> 401 (GlobalExceptionHandler).
    // The success/failure is logged by AuthenticationEventListener.
    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtUtils.generateToken(userDetails.getUsername());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookie(token).toString())
                .body(Map.of("message", "Successfully logged in"));
    }

    // Optional homework: an existing username makes UserService throw
    // EntityExistsException, which GlobalExceptionHandler turns into 400.
    @PostMapping("/signup")
    public ResponseEntity<String> registerUser(@Valid @RequestBody SignupRequest request) {
        userService.createUser(request);
        return ResponseEntity.ok("User registered successfully!");
    }

    // Lab 9: log in with a Google ID token, then issue our own JWT cookie
    @PostMapping("/google")
    public ResponseEntity<?> loginWithGoogle(@Valid @RequestBody GoogleAuthRequest request) {
        GoogleIdToken idToken;
        try {
            idToken = googleVerifier.verify(request.getCredential());
        } catch (Exception e) {
            logger.warn("Failed Google login attempt [could not verify ID token]: {}", e.getMessage());
            idToken = null;
        }
        if (idToken == null) {
            logger.warn("Failed Google login attempt [invalid ID token]");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid token");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
            logger.warn("Failed Google login attempt [email not verified]");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Email not verified");
        }

        String email = payload.getEmail();
        String name = (String) payload.get("name");

        User user = userService.findOrCreateGoogleUser(email, name);
        String token = jwtUtils.generateToken(user.getUsername());

        // Homework (Lab 5): log who signed in and with which role
        logger.info("{} has successfully logged in with Google, roles [{}]",
                user.getUsername(), user.getRole());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookie(token).toString())
                .body(Map.of("message", "Successfully logged in using Google"));
    }

    // Lab 8: the frontend cannot read the HttpOnly cookie, so it asks the API who it is.
    // Homework (Lab 8): include the role so the frontend can show admin menus.
    @GetMapping("/me")
    public ResponseEntity<?> me(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("No auth token");
        }

        // Throws JwtException subclasses -> handled in GlobalExceptionHandler (401)
        jwtUtils.validateJwtToken(token);
        String username = jwtUtils.getUsernameFromToken(token);
        User user = userService.getUser(username);

        return ResponseEntity.ok(new UserInfoResponse(user.getUsername(), user.getRole()));
    }

    // Lab 8: invalidate the token and clear the cookie
    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        String token = extractToken(request);
        if (token != null) {
            jwtUtils.invalidateToken(token);
            logger.info("A user has logged out");
        }

        ResponseCookie cleared = ResponseCookie.from(SecurityConfig.AUTH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(true)
                .path("/")
                .maxAge(0)        // expires immediately
                .sameSite("Strict")
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .body("Logged out");
    }

    // Lab 8: HttpOnly, Secure, SameSite=Strict, __Host- prefixed cookie (OWASP ASVS V3.3)
    private ResponseCookie authCookie(String token) {
        return ResponseCookie.from(SecurityConfig.AUTH_COOKIE_NAME, token)
                .httpOnly(true)          // Javascript cannot read cookie
                .secure(true)            // HTTPS only
                .path("/")
                .maxAge(Duration.ofMillis(jwtExpirationMs))   // same lifetime as the JWT
                .sameSite("Strict")
                .build();
    }

    // Cookie first (frontend); fall back to a Bearer header (Postman)
    private String extractToken(HttpServletRequest request) {
        String token = JwtCookieAuthFilter.extractTokenFromCookie(request);
        if (token != null && !token.isBlank())
            return token;

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer "))
            return authHeader.substring(7);
        return null;
    }
}
