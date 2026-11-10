package backend.order;

import backend.dto.PlaceOrderRequest;
import backend.dto.ProductRequest;
import backend.dto.ShippingAddressRequest;
import backend.exception.ConflictException;
import backend.model.OrderStatus;
import backend.model.PaymentMethod;
import backend.model.Role;
import backend.service.CartService;
import backend.service.OrderService;
import backend.service.PricingService;
import backend.service.ProductService;
import backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Service-level tests of the consistency guarantees: no overselling under concurrency, idempotent
 * checkout under concurrent duplicates, pricing rules and the order state machine.
 */
@SpringBootTest
class OrderServiceTest {

    private static final String PASSWORD = "Str0ngPassw0rd!";

    @Autowired
    private OrderService orderService;
    @Autowired
    private CartService cartService;
    @Autowired
    private ProductService productService;
    @Autowired
    private UserService userService;
    @Autowired
    private PricingService pricingService;

    private UUID newUser() {
        return userService.createUser("buyer-" + UUID.randomUUID() + "@example.com", PASSWORD, "Buyer",
                Set.of(Role.CUSTOMER)).getId();
    }

    private Long newProduct(int stock) {
        return productService.create(new ProductRequest("Concurrency product " + UUID.randomUUID(), "d", "B",
                new BigDecimal("100.00"), null, 1L, "https://picsum.photos/seed/c/400/400", stock, false, true)).id();
    }

    private static PlaceOrderRequest orderRequest(String note) {
        return new PlaceOrderRequest(new ShippingAddressRequest("Test Buyer", "0771234567", "12 Galle Road", null,
                "Colombo", null, null, "LK"), PaymentMethod.CASH_ON_DELIVERY, note);
    }

    private static List<Object> runConcurrently(List<Callable<Object>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (Callable<Object> task : tasks) {
            futures.add(pool.submit((Callable<Object>) () -> {
                ready.countDown();
                go.await();
                try {
                    return task.call();
                } catch (Exception e) {
                    return e;
                }
            }));
        }
        ready.await();
        go.countDown();
        List<Object> results = new ArrayList<>();
        for (Future<Object> f : futures) {
            results.add(f.get());
        }
        pool.shutdown();
        return results;
    }

    @Test
    void theLastUnitIsNeverSoldTwice() throws Exception {
        for (int round = 0; round < 15; round++) {
            Long productId = newProduct(1);
            UUID a = newUser();
            UUID b = newUser();
            cartService.add(a, productId, 1);
            cartService.add(b, productId, 1);

            List<Object> results = runConcurrently(List.of(
                    () -> orderService.placeOrder(a, "key-a-" + UUID.randomUUID(), orderRequest(null)),
                    () -> orderService.placeOrder(b, "key-b-" + UUID.randomUUID(), orderRequest(null))));

            long successes = results.stream().filter(r -> r instanceof OrderService.PlacedOrder).count();
            long conflicts = results.stream().filter(r -> r instanceof ConflictException).count();
            assertThat(successes).as("round %d", round).isEqualTo(1);
            assertThat(conflicts).as("round %d", round).isEqualTo(1);
            assertThat(productService.getAdmin(productId).stock()).isZero();
        }
    }

    @Test
    void concurrentDuplicateCheckoutCreatesExactlyOneOrder() throws Exception {
        Long productId = newProduct(10);
        UUID user = newUser();
        cartService.add(user, productId, 2);
        String key = "same-key-" + UUID.randomUUID();
        PlaceOrderRequest request = orderRequest(null);

        List<Object> results = runConcurrently(List.of(
                () -> orderService.placeOrder(user, key, request),
                () -> orderService.placeOrder(user, key, request),
                () -> orderService.placeOrder(user, key, request),
                () -> orderService.placeOrder(user, key, request)));

        long created = results.stream()
                .filter(r -> r instanceof OrderService.PlacedOrder p && !p.replay()).count();
        assertThat(created).isEqualTo(1);
        assertThat(orderService.listMine(user, 0, 10).totalItems()).isEqualTo(1);
        assertThat(productService.getAdmin(productId).stock()).isEqualTo(8); // reserved once, not four times
    }

    @Test
    void retryAfterAFailedCheckoutWithTheSameKeyIsAllowed() {
        UUID user = newUser();
        String key = "retry-key-" + UUID.randomUUID();

        // Empty cart: fails and must not burn the key.
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> orderService.placeOrder(user, key, orderRequest(null)))
                .isInstanceOf(backend.exception.BadRequestException.class);

        cartService.add(user, newProduct(5), 1);
        assertThat(orderService.placeOrder(user, key, orderRequest(null)).replay()).isFalse();
    }

    @Test
    void shippingIsFlatBelowTheThresholdAndFreeFromIt() {
        assertThat(pricingService.price(new BigDecimal("500")).shippingFee()).isEqualByComparingTo("350");
        assertThat(pricingService.price(new BigDecimal("500")).total()).isEqualByComparingTo("850");
        assertThat(pricingService.price(new BigDecimal("9999.99")).shippingFee()).isEqualByComparingTo("350");
        assertThat(pricingService.price(new BigDecimal("10000")).shippingFee()).isEqualByComparingTo("0");
        assertThat(pricingService.price(BigDecimal.ZERO).shippingFee()).isEqualByComparingTo("0");
    }

    @Test
    void orderStatusMachineAllowsOnlyTheDocumentedMoves() {
        assertThat(OrderStatus.PENDING_PAYMENT.canTransitionTo(OrderStatus.CONFIRMED)).isTrue();
        assertThat(OrderStatus.PENDING_PAYMENT.canTransitionTo(OrderStatus.SHIPPED)).isFalse();
        assertThat(OrderStatus.CONFIRMED.canTransitionTo(OrderStatus.PROCESSING)).isTrue();
        assertThat(OrderStatus.PROCESSING.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.SHIPPED.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
        assertThat(OrderStatus.SHIPPED.canTransitionTo(OrderStatus.DELIVERED)).isTrue();
        for (OrderStatus next : OrderStatus.values()) {
            assertThat(OrderStatus.DELIVERED.canTransitionTo(next)).isFalse();
            assertThat(OrderStatus.CANCELLED.canTransitionTo(next)).isFalse();
        }
        assertThat(OrderStatus.CONFIRMED.isCancellableByCustomer()).isTrue();
        assertThat(OrderStatus.PROCESSING.isCancellableByCustomer()).isFalse();
    }
}
