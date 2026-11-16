package backend.repository.jdbc;

import backend.model.Payment;
import backend.model.PaymentStatus;
import backend.repository.PageResult;
import backend.repository.PaymentRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** PostgreSQL implementation of {@link PaymentRepository}. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcPaymentRepository implements PaymentRepository {

    private static final String COLUMNS = "id, order_id, user_id, amount, currency, status, gateway_payment_id, "
            + "status_code, note, created_at, updated_at";

    private static final RowMapper<Payment> MAPPER = (rs, i) -> new Payment(Sql.uuid(rs, "id"),
            Sql.uuid(rs, "order_id"), Sql.uuid(rs, "user_id"), rs.getBigDecimal("amount"), rs.getString("currency"),
            PaymentStatus.valueOf(rs.getString("status")), rs.getString("gateway_payment_id"),
            rs.getString("status_code"), rs.getString("note"), Sql.instant(rs, "created_at"),
            Sql.instant(rs, "updated_at"));

    private final JdbcClient jdbc;

    public JdbcPaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(Payment p) {
        jdbc.sql("INSERT INTO payments (" + COLUMNS + ") VALUES (:id, :order, :user, :amount, :currency, :status, "
                        + ":gateway, :code, :note, :created, :updated) ON CONFLICT (id) DO UPDATE SET "
                        + "status = EXCLUDED.status, gateway_payment_id = EXCLUDED.gateway_payment_id, "
                        + "status_code = EXCLUDED.status_code, note = EXCLUDED.note, updated_at = EXCLUDED.updated_at")
                .param("id", p.id()).param("order", p.orderId()).param("user", p.userId())
                .param("amount", p.amount()).param("currency", p.currency()).param("status", p.status().name())
                .param("gateway", p.gatewayPaymentId()).param("code", p.statusCode()).param("note", p.note())
                .param("created", Sql.ts(p.createdAt())).param("updated", Sql.ts(p.updatedAt())).update();
    }

    @Override
    public List<Payment> findByOrderId(UUID orderId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM payments WHERE order_id = :order "
                        + "ORDER BY created_at DESC, id DESC").param("order", orderId).query(MAPPER).list();
    }

    @Override
    public PageResult<Payment> search(PaymentStatus status, int page, int size) {
        String where = status == null ? "" : " WHERE status = :status";
        JdbcClient.StatementSpec count = jdbc.sql("SELECT count(*) FROM payments" + where);
        JdbcClient.StatementSpec rows = jdbc.sql("SELECT " + COLUMNS + " FROM payments" + where
                + " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset");
        if (status != null) {
            count = count.param("status", status.name());
            rows = rows.param("status", status.name());
        }
        long total = count.query(Long.class).single();
        return new PageResult<>(rows.param("limit", size).param("offset", (long) page * size).query(MAPPER).list(),
                total);
    }
}
