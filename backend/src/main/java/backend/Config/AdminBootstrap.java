package backend.config;

import backend.dto.UserResponse;
import backend.model.Role;
import backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Creates the first administrator at startup when {@code app.bootstrap.admin-email} and
 * {@code app.bootstrap.admin-password} are set (environment variables {@code APP_BOOTSTRAP_ADMIN_EMAIL} /
 * {@code APP_BOOTSTRAP_ADMIN_PASSWORD}) and no administrator exists yet. This is how production gets its first
 * admin, since public registration only creates customers. Leave the variables unset afterwards and change the
 * password right away (POST /api/v1/users/me/password). With the in-memory store the admin is re-created on every start.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final int MIN_PASSWORD_LENGTH = 10;

    private final UserService userService;
    private final AppProperties props;

    public AdminBootstrap(UserService userService, AppProperties props) {
        this.userService = userService;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrap(props.bootstrap().adminEmail(), props.bootstrap().adminPassword());
    }

    /** Package-private so it can be tested without building the whole configuration. */
    void bootstrap(String email, String password) {
        boolean emailSet = email != null && !email.isBlank();
        boolean passwordSet = password != null && !password.isBlank();
        if (!emailSet && !passwordSet) {
            return; // feature switched off
        }
        if (!emailSet || !passwordSet) {
            throw new IllegalStateException("Admin bootstrap needs both app.bootstrap.admin-email and admin-password.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("app.bootstrap.admin-password must be at least " + MIN_PASSWORD_LENGTH
                    + " characters.");
        }
        boolean adminExists = userService.listUsers().stream().map(UserResponse::roles)
                .anyMatch(roles -> roles.contains(Role.ADMIN));
        if (adminExists) {
            return;
        }
        userService.createUser(email, password, "Administrator", Set.of(Role.ADMIN, Role.CUSTOMER));
        log.warn("Bootstrap administrator created for the configured email. Change the password now and remove "
                + "APP_BOOTSTRAP_ADMIN_* from the environment.");
    }
}
