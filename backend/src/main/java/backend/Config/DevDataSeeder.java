package backend.config;

import backend.model.Role;
import backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Creates two well-known accounts so the API can be tried immediately.
 *
 * <p><b>DEV PROFILE ONLY</b> ({@code @Profile("dev")}): the password is public knowledge, so
 * this class must never run in production. Accounts live in memory and vanish on restart.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements ApplicationRunner {

    public static final String ADMIN_EMAIL = "admin@shopkart.local";
    public static final String CUSTOMER_EMAIL = "customer@shopkart.local";
    public static final String DEV_PASSWORD = "ChangeMe!12345";

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserService userService;

    public DevDataSeeder(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(ADMIN_EMAIL, "Dev Admin", Set.of(Role.ADMIN, Role.CUSTOMER));
        seed(CUSTOMER_EMAIL, "Dev Customer", Set.of(Role.CUSTOMER));
        log.warn("DEV accounts seeded: {} and {} (password in DevDataSeeder). Never use in production.",
                ADMIN_EMAIL, CUSTOMER_EMAIL);
    }

    private void seed(String email, String name, Set<Role> roles) {
        if (userService.findByEmail(email).isEmpty()) {
            userService.createUser(email, DEV_PASSWORD, name, roles);
        }
    }
}
