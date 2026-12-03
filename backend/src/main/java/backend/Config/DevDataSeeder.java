package backend.config;

import backend.model.Role;
import backend.dto.ProductRequest;
import backend.model.Store;
import backend.model.User;
import backend.service.ProductService;
import backend.service.StoreService;
import backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Creates demo customer, admin and vendor accounts for local development.
 *
 * <p><b>DEV PROFILE ONLY</b> ({@code @Profile("dev & !prod")}): the password is public knowledge, so
 * this class must never run in production. With PostgreSQL the seeded accounts persist across restarts.
 */
@Component
@Profile("dev & !prod")
public class DevDataSeeder implements ApplicationRunner {

    public static final String ADMIN_EMAIL = "admin@shopkart.local";
    public static final String CUSTOMER_EMAIL = "customer@shopkart.local";
    public static final String VENDOR_EMAIL = "vendor@shopkart.local";
    public static final String DEV_PASSWORD = "ChangeMe!12345";

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final UserService userService;
    private final StoreService storeService;
    private final ProductService productService;

    public DevDataSeeder(UserService userService, StoreService storeService, ProductService productService) {
        this.userService = userService;
        this.storeService = storeService;
        this.productService = productService;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed(ADMIN_EMAIL, "Dev Admin", Set.of(Role.ADMIN, Role.CUSTOMER));
        seed(CUSTOMER_EMAIL, "Dev Customer", Set.of(Role.CUSTOMER));
        seedVendor();
        log.warn("DEV accounts seeded: {}, {} and {} (password in DevDataSeeder). Never use in production.",
                ADMIN_EMAIL, CUSTOMER_EMAIL, VENDOR_EMAIL);
    }

    private void seed(String email, String name, Set<Role> roles) {
        if (userService.findByEmail(email).isEmpty()) {
            userService.createUser(email, DEV_PASSWORD, name, roles);
        }
    }

    /** A vendor with an approved demo store and two products, so the vendor flows can be tried immediately. */
    private void seedVendor() {
        if (userService.findByEmail(VENDOR_EMAIL).isPresent()) {
            return;
        }
        User vendor = userService.createUser(VENDOR_EMAIL, DEV_PASSWORD, "Dev Vendor", Set.of(Role.CUSTOMER));
        Store store = storeService.createApproved(vendor, "Demo Vendor Store", "A demo store seeded for development.");
        productService.createForStore(store.id(), new ProductRequest("Demo Vendor Lamp", "Seeded demo product.",
                "DemoBrand", new BigDecimal("1500.00"), new BigDecimal("1900.00"), 3L,
                "https://picsum.photos/seed/vendor-lamp/400/400", 25, false, true));
        productService.createForStore(store.id(), new ProductRequest("Demo Vendor Notebook", "Seeded demo product.",
                "DemoBrand", new BigDecimal("450.00"), null, 7L, "https://picsum.photos/seed/vendor-notebook/400/400",
                100, false, true));
    }
}
