package backend.repository;

import backend.model.Payment;
import backend.model.PaymentStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Temporary in-memory payment store (lost on restart). Replace with a database table. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryPaymentRepository implements PaymentRepository {

    private static final Comparator<Payment> NEWEST_FIRST =
            Comparator.comparing(Payment::createdAt).thenComparing(Payment::id).reversed();

    private final Map<UUID, Payment> payments = new ConcurrentHashMap<>();

    @Override
    public void save(Payment payment) {
        payments.put(payment.id(), payment);
    }

    @Override
    public List<Payment> findByOrderId(UUID orderId) {
        return payments.values().stream().filter(p -> p.orderId().equals(orderId)).sorted(NEWEST_FIRST).toList();
    }

    @Override
    public PageResult<Payment> search(PaymentStatus status, int page, int size) {
        return PageResult.slice(payments.values().stream()
                .filter(p -> status == null || p.status() == status).sorted(NEWEST_FIRST).toList(), page, size);
    }
}
