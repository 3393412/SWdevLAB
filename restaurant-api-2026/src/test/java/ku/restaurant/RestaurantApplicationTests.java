package ku.restaurant;

import jakarta.servlet.http.Cookie;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import ku.restaurant.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:restaurant-test",
        "spring.datasource.username=test",
        "spring.datasource.password=test",
        "server.ssl.enabled=false",
        "jwt.secret=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        "db.secret=0123456789abcdef0123456789abcdef",
        "google.clientId=test-client-id",
        "cors.allowed-origin=https://localhost:3001",
        "logging.file.name="
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class RestaurantApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private void signup(String username, String password, String name) throws Exception {
        mvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s","name":"%s"}
                                """.formatted(username, password, name)))
                .andExpect(status().isOk());
    }

    private Cookie login(String username, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie(SecurityConfig.AUTH_COOKIE_NAME);
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private void makeAdmin(String username) {
        User user = userRepository.findByUsername(username);
        user.setRole("ROLE_ADMIN");
        userRepository.save(user);
    }

    @Test
    void signupValidationErrorsReturn400() throws Exception {
        mvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"aa","password":"bb","name":"Jenny1"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").exists())
                .andExpect(jsonPath("$.password").exists())
                .andExpect(jsonPath("$.name").exists());
    }

    @Test
    void duplicateUsernameReturns400() throws Exception {
        signup("dupuser", "password123", "Dup User");
        mvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"dupuser","password":"password123","name":"Dup"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Error: Username is already taken"));
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        signup("wrongpw", "password123", "Wrong Pw");
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"wrongpw","password":"nope-nope"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginSetsSecureHttpOnlyHostCookie() throws Exception {
        signup("cookieuser", "password123", "Cookie User");
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"cookieuser","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie)
                .startsWith("__Host-token=")
                .contains("Path=/", "Secure", "HttpOnly", "SameSite=Strict")
                .doesNotContain("Domain=");
        // The token is not in the body
        assertThat(result.getResponse().getContentAsString()).doesNotContain("eyJ");
    }

    @Test
    void restaurantsNeedAuthentication() throws Exception {
        mvc.perform(get("/api/restaurants")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidJwtIsHandledByGlobalExceptionHandler() throws Exception {
        mvc.perform(get("/api/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Error: Unauthorized"));

        mvc.perform(get("/api/restaurants")
                        .cookie(new Cookie(SecurityConfig.AUTH_COOKIE_NAME, "garbage")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanReadButOnlyAdminCanWrite() throws Exception {
        signup("jenny", "password123", "Jenny Smith");
        signup("boss", "password123", "Boss Trump");
        makeAdmin("boss");
        Cookie jenny = login("jenny", "password123");
        Cookie boss = login("boss", "password123");

        String body = """
                {"name":"Art of Coffee","rating":5.0,"location":"Bangkhen"}
                """;

        mvc.perform(post("/api/restaurants").cookie(jenny)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        MvcResult created = mvc.perform(post("/api/restaurants").cookie(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andReturn();
        String id = com.jayway.jsonpath.JsonPath.read(
                created.getResponse().getContentAsString(), "$.id");

        // duplicate name -> 400
        mvc.perform(post("/api/restaurants").cookie(boss)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        // invalid rating -> 400 with field error
        mvc.perform(post("/api/restaurants").cookie(boss)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bellini's","rating":9,"location":"Bangkhen"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.rating").value("Rating cannot exceed 5"));

        // pagination DTO shape
        mvc.perform(get("/api/restaurants?offset=0&pageSize=10").cookie(jenny))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Art of Coffee"))
                .andExpect(jsonPath("$.page.size").value(10));

        mvc.perform(get("/api/restaurants?sortBy=password").cookie(jenny))
                .andExpect(status().isBadRequest());

        // not found -> 404, bad UUID -> 400
        mvc.perform(get("/api/restaurants/00000000-0000-0000-0000-000000000000").cookie(jenny))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/restaurants/not-a-uuid").cookie(jenny))
                .andExpect(status().isBadRequest());

        // a normal user cannot delete, admin can
        mvc.perform(delete("/api/restaurants/" + id).cookie(jenny))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/restaurants/" + id).cookie(boss))
                .andExpect(status().isOk());
    }

    @Test
    void meReturnsUsernameAndRole_andLogoutRevokesToken() throws Exception {
        signup("meuser", "password123", "Me User");
        Cookie cookie = login("meuser", "password123");

        mvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("meuser"))
                .andExpect(jsonPath("$.role").value("ROLE_USER"));

        mvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("Max-Age=0")));

        // the old token no longer works
        mvc.perform(get("/api/restaurants").cookie(cookie))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nameIsEncryptedInTheDatabase() throws Exception {
        signup("cryptouser", "password123", "Secret Name");

        String stored = jdbc.queryForObject(
                "SELECT name FROM user_info WHERE username = 'cryptouser'", String.class);
        assertThat(stored).isNotEqualTo("Secret Name").doesNotContain("Secret");

        assertThat(userRepository.findByUsername("cryptouser").getName())
                .isEqualTo("Secret Name");
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/restaurants"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Content-Security-Policy"));
    }

    @Test
    void corsAllowsOnlyTheFrontendOrigin() throws Exception {
        mvc.perform(options("/api/restaurants")
                        .header("Origin", "https://localhost:3001")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://localhost:3001"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mvc.perform(options("/api/restaurants")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidGoogleTokenReturns401() throws Exception {
        mvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"credential":"not-a-google-token"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
