# Restaurant API (Labs 1–9)

Spring Boot 4 / Java 25 backend. The React frontend for Labs 8–9 is in `../restaurant-frontend`.

## Where each lab is

| Lab | What | Main files |
|---|---|---|
| 1 | REST API + Spring Data JPA | `controller/RestaurantController`, `service/RestaurantService`, `repository/RestaurantRepository` |
| 2 | UUID, DTO, Spring Security, signup/login with JWT, Argon2id | `dto/*`, `entity/User`, `security/JwtUtil`, `security/JwtAuthFilter`, `security/SecurityConfig` |
| 3 | PostgreSQL (docker), Spring profiles (`dev` = PostgreSQL, `test` = H2), RBAC | `application-dev.properties`, `application-test.properties`, `SecurityConfig` |
| 4 | Input validation, error handling | `dto/*` (annotations), `controller/GlobalExceptionHandler` |
| 5 | Logging (login success/failure, errors) to `log/restaurant-api.log` | `listener/AuthenticationEventListener`, `GlobalExceptionHandler` |
| 6 | Pagination | `RestaurantController#getAllRestaurants`, `config/JacksonConfig` |
| 7 | Column-level encryption of `User.name` | `security/AttributeEncryptor` |
| 8 | JWT in `__Host-` HttpOnly/Secure/SameSite=Strict cookie, CORS, HTTPS, `/me`, logout, secure headers | `AuthenticationController`, `security/JwtCookieAuthFilter`, `security/CorsConfig` |
| 9 | Google OAuth login | `AuthenticationController#loginWithGoogle`, `UserService#findOrCreateGoogleUser` |

## Assignment homework

1. **JWT exceptions go to `GlobalExceptionHandler`.** `JwtUtil` no longer catches anything.
   The filters (`AbstractJwtAuthFilter`, shared by `JwtAuthFilter` and `JwtCookieAuthFilter`)
   pass the exception to Spring's `HandlerExceptionResolver`, which runs the matching
   `@ExceptionHandler`: signature, malformed, expired, unsupported, revoked token, empty token, or unknown user.
2. **Access-control logs with roles.**
   - Successful login logs the user's roles (`AuthenticationEventListener`, and Google login in `AuthenticationController`).
   - Denied requests log the user, roles, method and URL (`security/AccessDeniedHandlerJwt`).
   - Each authenticated request is logged at DEBUG with its roles (`AbstractJwtAuthFilter`).
3. **(Optional) `EntityExistsException` for an existing username.** `UserService#createUser`
   throws it, and `AuthenticationController#registerUser` no longer checks for it.
4. **Lab 8 homework.** `UserInfoResponse` includes `role`. The frontend shows "Add Restaurant" only to admins.

## Other security fixes beyond the lab handouts

- `DELETE` RBAC rule uses `/api/restaurants/**`. The handout's `/api/restaurants` did not match `/api/restaurants/{id}`, so normal users could delete.
- Google accounts get a random password. With the handout's fixed `"NO_PASSWORD"`, anyone could log in to a Google account with a password.
  Also, Google login cannot take over an existing local (password) account, and it requires `email_verified`.
- Logout really revokes the token (`JwtUtil` checks its token store).
- `AttributeEncryptor` uses AES-GCM with a random IV and creates a new `Cipher` per call. Plain `"AES"` means ECB mode, and a shared `Cipher` is not thread-safe.
- Pagination caps `pageSize` at 100 and whitelists `sortBy`.
- Usernames are restricted to safe characters because they are logged.
- A catch-all error handler returns generic messages to the client and logs the details.

## Run

```bash
# PostgreSQL for the dev profile
docker run --name postgres_restaurant -e POSTGRES_USER=manager -e POSTGRES_PASSWORD=abc123 -p 5432:5432 -d postgres

# HTTPS certificate (Lab 8)
mkcert -install
mkcert -pkcs12 localhost      # rename localhost.p12 -> src/main/resources/keystore.p12

cp src/main/resources/.env.example src/main/resources/.env   # then fill in secrets
./mvnw spring-boot:run        # https://localhost:8443
./mvnw test                   # integration tests on H2 (test profile)
```
