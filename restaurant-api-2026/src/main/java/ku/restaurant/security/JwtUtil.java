package ku.restaurant.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private int jwtExpirationMs;

    private SecretKey key;

    // Lab 8: Key: token -> value: username.
    // In production we would keep this in a shared store such as Redis.
    private final Map<String, String> tokenStore = new ConcurrentHashMap<>();

    // Initializes the key after the class is instantiated and
    // the jwtSecret is injected, preventing the repeated creation
    // of the key and enhancing performance
    @PostConstruct
    public void init() {
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // Generate JWT token
    public String generateToken(String username) {
        String token = Jwts.builder()
                .subject(username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        tokenStore.put(token, username);
        return token;
    }

    // Get username from JWT token
    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    /**
     * Validate JWT token.
     *
     * Homework: this method no longer catches the exceptions itself.
     * SecurityException / SignatureException, MalformedJwtException,
     * ExpiredJwtException, UnsupportedJwtException and IllegalArgumentException
     * propagate to the caller and are handled (and logged) by
     * {@link ku.restaurant.controller.GlobalExceptionHandler}.
     */
    public void validateJwtToken(String token) {
        parseClaims(token);

        // Lab 8: a token removed at logout is no longer accepted,
        // even though its signature and expiry are still valid.
        if (!tokenStore.containsKey(token))
            throw new JwtException("JWT token has been revoked");
    }

    public void invalidateToken(String token) {
        tokenStore.remove(token);
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
