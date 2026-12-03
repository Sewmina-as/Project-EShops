package backend.persistence;

import backend.model.Order;
import backend.model.RefreshToken;
import backend.model.Role;
import backend.repository.IdempotencyStore;
import backend.repository.OrderRepository;
import backend.repository.ProductRepository;
import backend.repository.RefreshTokenRepository;
import backend.repository.StockShortfall;
import backend.service.DevPaymentSimulator;
import backend.service.UserService;
import backend.support.ApiClient;
import backend.support.PostgresContainerSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Database-specific guarantees, against a real PostgreSQL started with Docker (skipped when Docker is unavailable):
 * migrations and seeds, constraints, and the atomic operations the checkout depends on.
 * The CI workflow additionally runs the whole test suite against PostgreSQL.
 */
@SpringBootTest(properties = "app.security.rate-limit.auth-requests=1000")
@ActiveProfiles({"dev", "postgres"})
@AutoConfigureMockMvc
@EnabledIf("backend.support.PostgresContainerSupport#databaseAvailable")
class PostgresPersistenceTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        if (PostgresContainerSupport.useExternalDatabase()) return;
        registry.add("spring.datasource.url", PostgresContainerSupport::jdbcUrl);
        registry.add("spring.datasource.username", PostgresContainerSupport::username);
        registry.add("spring.datasource.password", PostgresContainerSupport::password);
    }

    @Autowired
    private JdbcClient jdbc;
    @Autowired
    private DevPaymentSimulator simulator;
    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserService userService;
    @Autowired
    private IdempotencyStore idempotency;
    @Autowired
    private RefreshTokenRepository refreshTokens;
    @Autowired
    private ProductRepository products;
    @Autowired
    private OrderRepository orders;

    private static <T> List<T> runConcurrently(int threads, Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return task.call();
            }));
        }
        ready.await();
        go.countDown();
        List<T> results = new ArrayList<>();
        for (Future<T> f : futures) {
            results.add(f.get());
        }
        pool.shutdown();
        return results;
    }

    @Test
    void concurrentSuccessfulNotificationsCreateOnePaymentAndOneConfirmation() throws Exception {
        ApiClient api = new ApiClient(mvc);
        var customer = api.newCustomer();
        long productId = api.newProduct(api.admin(), "1000.00", 5);
        api.addToCart(customer.bearer(), productId, 1);
        UUID orderId = UUID.fromString(api.placeOrder(customer.bearer(), "ONLINE"));
        UUID userId = orders.findById(orderId).orElseThrow().userId();

        runConcurrently(4, () -> {
            simulator.simulate(userId, orderId, DevPaymentSimulator.Result.SUCCESS, "127.0.0.1");
            return true;
        });

        assertThat(jdbc.sql("SELECT count(*) FROM payments WHERE order_id = :id AND status = 'SUCCESS'")
                .param("id", orderId).query(Long.class).single()).isEqualTo(1);
        assertThat(orders.findById(orderId).orElseThrow().history()).hasSize(2);
    }

    @Test
    void migrationsRanAndTheDemoCatalogIsSeeded() {
        assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE success").query(Long.class).single())
                .isGreaterThanOrEqualTo(2);
        assertThat(jdbc.sql("SELECT count(*) FROM categories").query(Long.class).single()).isGreaterThanOrEqualTo(8);
        assertThat(jdbc.sql("SELECT count(*) FROM products WHERE id <= 31").query(Long.class).single()).isEqualTo(31);
        assertThat(jdbc.sql("SELECT name FROM products WHERE id = 1").query(String.class).single())
                .isEqualTo("iPhone 15 Smartphone");
    }

    @Test
    void theDatabaseItselfRefusesNegativeStockAndDuplicateEmails() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE products SET stock = -1 WHERE id = 1").update())
                .isInstanceOf(DataIntegrityViolationException.class);

        String email = "dup-" + UUID.randomUUID() + "@example.com";
        assertThat(userService.createUser(email, "Str0ngPassw0rd!", "Dup", Set.of(Role.CUSTOMER))).isNotNull();
        assertThatThrownBy(() -> userService.createUser(email, "Str0ngPassw0rd!", "Dup", Set.of(Role.CUSTOMER)))
                .hasMessageContaining("already exists");
    }

    @Test
    void ofSeveralSimultaneousCheckoutsWithTheSameKeyExactlyOneProceeds() throws Exception {
        UUID user = userService.createUser("idem-" + UUID.randomUUID() + "@example.com", "Str0ngPassw0rd!", "Idem",
                Set.of(Role.CUSTOMER)).getId();
        String key = "key-" + UUID.randomUUID();

        List<IdempotencyStore.Outcome> outcomes = runConcurrently(8,
                () -> idempotency.begin(user, key, "same-hash", Instant.now()).outcome());

        assertThat(outcomes.stream().filter(o -> o == IdempotencyStore.Outcome.STARTED)).hasSize(1);
        assertThat(outcomes.stream().filter(o -> o == IdempotencyStore.Outcome.IN_PROGRESS)).hasSize(7);
    }

    @Test
    void ofSeveralSimultaneousUsesOfOneRefreshTokenExactlyOneWins() throws Exception {
        UUID user = userService.createUser("rt-" + UUID.randomUUID() + "@example.com", "Str0ngPassw0rd!", "Rt",
                Set.of(Role.CUSTOMER)).getId();
        String hash = "hash-" + UUID.randomUUID();
        refreshTokens.save(new RefreshToken(hash, user, UUID.randomUUID(), Instant.now().plusSeconds(3600), false));

        List<Boolean> results = runConcurrently(8, () -> refreshTokens.revokeIfActive(hash));

        assertThat(results.stream().filter(r -> r)).hasSize(1);
    }

    @Test
    void stockReservationIsAllOrNothingAndNeverOverSells() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        long scarce = api.newProduct(admin, "100.00", 1);
        long plenty = api.newProduct(admin, "100.00", 5);

        // One product cannot be reserved: nothing at all may change.
        List<StockShortfall> shortfalls = products.reserveStock(Map.of(scarce, 2, plenty, 2));
        assertThat(shortfalls).extracting(StockShortfall::productId).containsExactly(scarce);
        assertThat(api.stockOf(admin, scarce)).isEqualTo(1);
        assertThat(api.stockOf(admin, plenty)).isEqualTo(5);

        // Ten simultaneous buyers of the last unit: exactly one gets it.
        List<Boolean> wins = runConcurrently(10, () -> products.reserveStock(Map.of(scarce, 1)).isEmpty());
        assertThat(wins.stream().filter(w -> w)).hasSize(1);
        assertThat(api.stockOf(admin, scarce)).isZero();
    }

    @Test
    void ordersRoundTripWithShipmentsAndTheVersionCheckProtectsThem() throws Exception {
        ApiClient api = new ApiClient(mvc);
        String admin = api.admin();
        ApiClient.Vendor vendor = api.newVendor(admin);
        long platformProduct = api.newProduct(admin, "200.00", 5);
        long vendorProduct = api.newVendorProduct(vendor.bearer(), "300.00", 5);
        String customer = api.newCustomer().bearer();
        api.addToCart(customer, platformProduct, 1);
        api.addToCart(customer, vendorProduct, 2);

        String orderId = api.placeOrder(customer, "CASH_ON_DELIVERY");

        Order stored = orders.findById(UUID.fromString(orderId)).orElseThrow();
        assertThat(stored.shipments()).hasSize(2);
        assertThat(stored.items()).hasSize(2);
        assertThat(stored.history()).hasSize(1);
        assertThat(stored.shipments()).allSatisfy(s -> assertThat(s.history()).hasSize(1));
        assertThat(stored.version()).isZero();

        Order changed = stored.withShipments(stored.shipments(), stored.status(), Instant.now(), "note", null, true);
        assertThat(orders.replaceIfVersion(changed, 5)).isFalse();   // stale version: nothing changes
        assertThat(orders.replaceIfVersion(changed, 0)).isTrue();    // matching version wins
        assertThat(orders.replaceIfVersion(changed, 0)).isFalse();   // the same change cannot be applied twice

        Order reread = orders.findById(stored.id()).orElseThrow();
        assertThat(reread.version()).isEqualTo(1);
        assertThat(reread.history()).hasSize(2);
        assertThat(orders.existsDeliveredPurchase(stored.userId(), platformProduct)).isFalse();
    }
}
