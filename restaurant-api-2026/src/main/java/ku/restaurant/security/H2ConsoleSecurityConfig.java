package ku.restaurant.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;

// Lab 2/3: the H2 console is only for testing, so it is only opened in the "test" profile.
// With PostgreSQL (dev profile) this bean does not exist.
@Configuration
@Profile("test")
public class H2ConsoleSecurityConfig {

    @Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring().requestMatchers("/h2-console/**");
    }
}
