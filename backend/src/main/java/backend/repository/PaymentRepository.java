package backend.repository;

import backend.model.Payment;
import backend.model.PaymentStatus;

import java.util.List;
import java.util.UUID;

/** Storage abstraction for payment attempts. */
public interface PaymentRepository {

    /** Inserts or replaces the payment (matched by id). */
    void save(Payment payment);

    /** @return the order's payment attempts, newest first */
    List<Payment> findByOrderId(UUID orderId);

    /** All payments (admin), newest first, optionally restricted to one status. */
    PageResult<Payment> search(PaymentStatus status, int page, int size);
}
