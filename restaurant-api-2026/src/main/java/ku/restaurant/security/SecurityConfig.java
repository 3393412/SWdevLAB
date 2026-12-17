package ku.restaurant.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
public class SecurityConfig {

    // Lab 8: one place for the cookie name (DRY).
    // The __Host- prefix requires Secure, Path=/ and no Domain attribute.
    public static final String AUTH_COOKIE_NAME = "__Host-token";

    private final UnauthorizedEntryPointJwt unauthorizedHandler;
    private final AccessDeniedHandlerJwt accessDeniedHandler;
    private final JwtAuthFilter jwtAuthFilter;
    private final JwtCookieAuthFilter jwtCookieAuthFilter;

    @Autowired
    public SecurityConfig(UnauthorizedEntryPointJwt unauthorizedHandler,
                          AccessDeniedHandlerJwt accessDeniedHandler,
                          JwtAuthFilter jwtAuthFilter,
                          JwtCookieAuthFilter jwtCookieAuthFilter) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.accessDeniedHandler = accessDeniedHandler;
        this.jwtAuthFilter = jwtAuthFilter;
        this.jwtCookieAuthFilter = jwtCookieAuthFilter;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // Lab 8: CORS rules come from the CorsConfigurationSource bean in CorsConfig
            .cors(Customizer.withDefaults())
            // Disable CSRF (not needed for stateless JWT; the cookie is SameSite=Strict)
            .csrf(csrf -> csrf.disable())
            // Set session management to stateless
            .sessionManagement(sessionMnt ->
                    sessionMnt.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            // 401 for missing/invalid login, 403 (logged with roles) for wrong role
            .exceptionHandling(exceptionHandling -> exceptionHandling
                    .authenticationEntryPoint(unauthorizedHandler)
                    .accessDeniedHandler(accessDeniedHandler)
            )
            // Lab 8 (V): secure HTTP response headers
            .headers(headers -> headers
                    .contentSecurityPolicy(csp ->
                            csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                    .httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31536000))
                    .referrerPolicy(referrer ->
                            referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                    .frameOptions(frame -> frame.deny())
            )
            // Lab 3: role-based access control (RBAC)
            .authorizeHttpRequests(authorizeRequests -> authorizeRequests
                    // Our public endpoints
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers("/error").permitAll()
                    // Role-based endpoints
                    .requestMatchers(HttpMethod.GET, "/api/restaurants/**")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/restaurants")
                        .hasAuthority("ROLE_ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/restaurants")
                        .hasAuthority("ROLE_ADMIN")
                    // "/**" so that DELETE /api/restaurants/{id} is covered too
                    .requestMatchers(HttpMethod.DELETE, "/api/restaurants/**")
                        .hasAuthority("ROLE_ADMIN")
                    .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")
                    // All other endpoints require authentication
                    .anyRequest().authenticated()
            );

        // Add the JWT filters: Bearer header (Postman, Lab 2) and cookie (frontend, Lab 8)
        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterBefore(jwtCookieAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // The JWT filters are @Components, so Spring Boot would also register them as
    // ordinary servlet filters and run them outside the security chain. Turn that off.
    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(JwtAuthFilter filter) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<JwtCookieAuthFilter> jwtCookieAuthFilterRegistration(
            JwtCookieAuthFilter filter) {
        FilterRegistrationBean<JwtCookieAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Argon2id. Recommended values are at least 19 MiB memory,
        // 2 iterations and 1 parallelism.
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
