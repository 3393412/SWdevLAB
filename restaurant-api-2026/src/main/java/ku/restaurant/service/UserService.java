package ku.restaurant.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import ku.restaurant.dto.SignupRequest;
import ku.restaurant.entity.User;
import ku.restaurant.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

@Service
public class UserService {

    public static final String PROVIDER_LOCAL = "local";
    public static final String PROVIDER_GOOGLE = "google";

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;

    @Autowired
    public UserService(UserRepository userRepository, PasswordEncoder encoder) {
        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    public boolean userExists(String username) {
        return userRepository.existsByUsername(username);
    }

    // Optional homework: throw EntityExistsException instead of returning
    // an error string from the controller. GlobalExceptionHandler turns it into 400.
    public void createUser(SignupRequest request) {
        if (userExists(request.getUsername()))
            throw new EntityExistsException("Username is already taken");

        User dao = new User();
        dao.setUsername(request.getUsername());
        dao.setPassword(encoder.encode(request.getPassword()));
        dao.setName(request.getName());
        dao.setRole("ROLE_USER");
        dao.setProvider(PROVIDER_LOCAL);
        dao.setCreatedAt(Instant.now());
        userRepository.save(dao);

        logger.info("New user registered: {} with role {}", dao.getUsername(), dao.getRole());
    }

    public User getUser(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null)
            throw new EntityNotFoundException("User not found");
        return user;
    }

    // Lab 9: find the Google user, or create one on first login
    public User findOrCreateGoogleUser(String email, String name) {
        User user = userRepository.findByUsername(email);

        if (user != null) {
            // A local account that happens to use this email as its username
            // must not be taken over through Google login (and vice versa).
            if (!PROVIDER_GOOGLE.equals(user.getProvider()))
                throw new EntityExistsException(
                        "This username is already registered with a password login");
            return user;
        }

        User dao = new User();
        dao.setUsername(email);
        dao.setName(name);
        // Spring's User needs a non-empty password. Use a random one nobody knows,
        // so a Google account can never be logged into with a guessable password.
        dao.setPassword(encoder.encode(randomPassword()));
        dao.setRole("ROLE_USER");
        dao.setProvider(PROVIDER_GOOGLE);
        dao.setCreatedAt(Instant.now());
        user = userRepository.save(dao);

        logger.info("New Google user created: {} with role {}", email, user.getRole());
        return user;
    }

    private static String randomPassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
