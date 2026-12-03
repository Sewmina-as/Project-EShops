package backend.repository.jdbc;

import backend.model.Order;
import backend.model.OrderItem;
import backend.model.OrderStatus;
import backend.model.PaymentMethod;
import backend.model.Shipment;
import backend.model.ShippingAddress;
import backend.model.StatusChange;
import backend.repository.OrderRepository;
import backend.repository.PageResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * PostgreSQL implementation of {@link OrderRepository}. An order is stored in five tables (header, items, shipments and
 * one status-history table). {@link #replaceIfVersion} is the optimistic lock:
 * {@code UPDATE orders ... WHERE id = ? AND version = ?}; only the caller whose version matches changes anything,
 * and the shipments and history are rewritten in the same transaction.
 */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcOrderRepository implements OrderRepository {

    private static final String HEADER_COLUMNS = "id, order_number, user_id, status, payment_method, ship_full_name, "
            + "ship_phone, ship_line1, ship_line2, ship_city, ship_district, ship_postal_code, ship_country, note, "
            + "subtotal, shipping_fee, total, currency, created_at, updated_at, version";

    /** The orders row as read; items, shipments and history are attached by {@link #hydrate}. */
    private record Header(UUID id, String orderNumber, UUID userId, OrderStatus status, PaymentMethod paymentMethod,
                          ShippingAddress address, String note, BigDecimal subtotal, BigDecimal shippingFee,
                          BigDecimal total, String currency, Instant createdAt, Instant updatedAt, long version) {
    }

    private record ShipmentRow(UUID id, UUID orderId, UUID storeId, String storeName, OrderStatus status,
                               String trackingNumber, BigDecimal subtotal) {
    }

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;

    public JdbcOrderRepository(JdbcClient jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ writes

    @Override
    public void insert(Order o) {
        tx.executeWithoutResult(status -> {
            ShippingAddress a = o.shippingAddress();
            jdbc.sql("INSERT INTO orders (" + HEADER_COLUMNS + ") VALUES (:id, :number, :user, :status, :method, "
                            + ":fullName, :phone, :line1, :line2, :city, :district, :postal, :country, :note, :subtotal, "
                            + ":fee, :total, :currency, :created, :updated, :version)")
                    .param("id", o.id()).param("number", o.orderNumber()).param("user", o.userId())
                    .param("status", o.status().name()).param("method", o.paymentMethod().name())
                    .param("fullName", a.fullName()).param("phone", a.phone()).param("line1", a.line1())
                    .param("line2", a.line2()).param("city", a.city()).param("district", a.district())
                    .param("postal", a.postalCode()).param("country", a.country()).param("note", o.note())
                    .param("subtotal", o.subtotal()).param("fee", o.shippingFee()).param("total", o.total())
                    .param("currency", o.currency()).param("created", Sql.ts(o.createdAt()))
                    .param("updated", Sql.ts(o.updatedAt())).param("version", o.version()).update();

            int line = 0;
            for (OrderItem item : o.items()) {
                jdbc.sql("INSERT INTO order_items (order_id, line_no, product_id, name, image_url, unit_price, "
                                + "quantity, line_total, store_id) VALUES (:order, :line, :product, :name, :image, "
                                + ":price, :qty, :lineTotal, :store)")
                        .param("order", o.id()).param("line", line++).param("product", item.productId())
                        .param("name", item.name()).param("image", item.imageUrl()).param("price", item.unitPrice())
                        .param("qty", item.quantity()).param("lineTotal", item.lineTotal())
                        .param("store", item.storeId()).update();
            }
            int position = 0;
            for (Shipment s : o.shipments()) {
                jdbc.sql("INSERT INTO shipments (id, order_id, position, store_id, store_name, status, tracking_number, "
                                + "subtotal) VALUES (:id, :order, :pos, :store, :storeName, :status, :tracking, :subtotal)")
                        .param("id", s.id()).param("order", o.id()).param("pos", position++)
                        .param("store", s.storeId()).param("storeName", s.storeName())
                        .param("status", s.status().name()).param("tracking", s.trackingNumber())
                        .param("subtotal", s.subtotal()).update();
            }
            insertHistory(o);
        });
    }

    @Override
    public boolean replaceIfVersion(Order updated, long expectedVersion) {
        Boolean replaced = tx.execute(status -> {
            int rows = jdbc.sql("UPDATE orders SET status = :status, updated_at = :updated, version = :version "
                            + "WHERE id = :id AND version = :expected")
                    .param("status", updated.status().name()).param("updated", Sql.ts(updated.updatedAt()))
                    .param("version", updated.version()).param("id", updated.id()).param("expected", expectedVersion)
                    .update();
            if (rows == 0) {
                return false; // someone else changed the order first
            }
            for (Shipment s : updated.shipments()) {
                jdbc.sql("UPDATE shipments SET status = :status, tracking_number = :tracking WHERE id = :id")
                        .param("status", s.status().name()).param("tracking", s.trackingNumber()).param("id", s.id())
                        .update();
            }
            jdbc.sql("DELETE FROM status_history WHERE order_id = :id").param("id", updated.id()).update();
            insertHistory(updated);
            return true;
        });
        return Boolean.TRUE.equals(replaced);
    }

    private void insertHistory(Order o) {
        for (StatusChange change : o.history()) {
            insertHistoryRow(o.id(), null, change);
        }
        for (Shipment s : o.shipments()) {
            for (StatusChange change : s.history()) {
                insertHistoryRow(o.id(), s.id(), change);
            }
        }
    }

    private void insertHistoryRow(UUID orderId, UUID shipmentId, StatusChange c) {
        jdbc.sql("INSERT INTO status_history (order_id, shipment_id, status, changed_at, note, changed_by) "
                        + "VALUES (:order, :shipment, :status, :at, :note, :by)")
                .param("order", orderId).param("shipment", shipmentId).param("status", c.status().name())
                .param("at", Sql.ts(c.at())).param("note", c.note()).param("by", c.changedBy()).update();
    }

    // ------------------------------------------------------------------ reads

    @Override
    public Optional<Order> findById(UUID id) {
        return hydrate(jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE id = :id").param("id", id)
                .query((rs, i) -> header(rs)).list()).stream().findFirst();
    }

    @Override
    public Optional<Order> findByOrderNumber(String orderNumber) {
        return hydrate(jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE order_number = :n")
                .param("n", orderNumber).query((rs, i) -> header(rs)).list()).stream().findFirst();
    }

    @Override
    public Optional<Order> findByIdForPayment(UUID key) {
        return hydrate(jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE id = :key FOR UPDATE")
                .param("key", key).query((rs, i) -> header(rs)).list()).stream().findFirst();
    }

    @Override
    public Optional<Order> findByNumberForPayment(String key) {
        return hydrate(jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE order_number = :key FOR UPDATE")
                .param("key", key).query((rs, i) -> header(rs)).list()).stream().findFirst();
    }

    @Override
    public boolean existsDeliveredPurchase(UUID userId, Long productId) {
        return Boolean.TRUE.equals(jdbc.sql("SELECT EXISTS (SELECT 1 FROM orders o JOIN order_items i ON i.order_id = o.id "
                        + "WHERE o.user_id = :u AND o.status = 'DELIVERED' AND i.product_id = :p)")
                .param("u", userId).param("p", productId).query(Boolean.class).single());
    }

    @Override
    public PageResult<Order> findByUser(UUID userId, int page, int size) {
        long total = jdbc.sql("SELECT count(*) FROM orders WHERE user_id = :u").param("u", userId)
                .query(Long.class).single();
        List<Header> headers = jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE user_id = :u "
                        + "ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset")
                .param("u", userId).param("limit", size).param("offset", (long) page * size)
                .query((rs, i) -> header(rs)).list();
        return new PageResult<>(hydrate(headers), total);
    }

    @Override
    public PageResult<Order> search(OrderStatus status, int page, int size) {
        String where = status == null ? "" : " WHERE status = :status";
        JdbcClient.StatementSpec count = jdbc.sql("SELECT count(*) FROM orders" + where);
        JdbcClient.StatementSpec rows = jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders" + where
                + " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset");
        if (status != null) {
            count = count.param("status", status.name());
            rows = rows.param("status", status.name());
        }
        long total = count.query(Long.class).single();
        List<Header> headers = rows.param("limit", size).param("offset", (long) page * size)
                .query((rs, i) -> header(rs)).list();
        return new PageResult<>(hydrate(headers), total);
    }

    @Override
    public PageResult<Order> findByStore(UUID storeId, OrderStatus shipmentStatus, int page, int size) {
        String filter = " FROM orders o WHERE EXISTS (SELECT 1 FROM shipments s WHERE s.order_id = o.id "
                + "AND s.store_id = :store" + (shipmentStatus == null ? "" : " AND s.status = :shipmentStatus") + ")";
        JdbcClient.StatementSpec count = jdbc.sql("SELECT count(*)" + filter).param("store", storeId);
        JdbcClient.StatementSpec rows = jdbc.sql("SELECT " + prefixed("o.", HEADER_COLUMNS) + filter
                + " ORDER BY o.created_at DESC, o.id DESC LIMIT :limit OFFSET :offset").param("store", storeId);
        if (shipmentStatus != null) {
            count = count.param("shipmentStatus", shipmentStatus.name());
            rows = rows.param("shipmentStatus", shipmentStatus.name());
        }
        long total = count.query(Long.class).single();
        List<Header> headers = rows.param("limit", size).param("offset", (long) page * size)
                .query((rs, i) -> header(rs)).list();
        return new PageResult<>(hydrate(headers), total);
    }

    @Override
    public List<Order> findPendingPaymentCreatedBefore(Instant cutoff) {
        return hydrate(jdbc.sql("SELECT " + HEADER_COLUMNS + " FROM orders WHERE status = 'PENDING_PAYMENT' "
                        + "AND created_at < :cutoff ORDER BY created_at").param("cutoff", Sql.ts(cutoff))
                .query((rs, i) -> header(rs)).list());
    }

    // ------------------------------------------------------------------ assembling orders

    private static String prefixed(String prefix, String columns) {
        List<String> parts = new ArrayList<>();
        for (String column : columns.split(",\\s*")) {
            parts.add(prefix + column.trim());
        }
        return String.join(", ", parts);
    }

    private static Header header(ResultSet rs) throws SQLException {
        ShippingAddress address = new ShippingAddress(rs.getString("ship_full_name"), rs.getString("ship_phone"),
                rs.getString("ship_line1"), rs.getString("ship_line2"), rs.getString("ship_city"),
                rs.getString("ship_district"), rs.getString("ship_postal_code"), rs.getString("ship_country"));
        return new Header(Sql.uuid(rs, "id"), rs.getString("order_number"), Sql.uuid(rs, "user_id"),
                OrderStatus.valueOf(rs.getString("status")), PaymentMethod.valueOf(rs.getString("payment_method")),
                address, rs.getString("note"), rs.getBigDecimal("subtotal"), rs.getBigDecimal("shipping_fee"),
                rs.getBigDecimal("total"), rs.getString("currency"), Sql.instant(rs, "created_at"),
                Sql.instant(rs, "updated_at"), rs.getLong("version"));
    }

    /** Loads items, shipments and histories of all given orders with three queries and assembles the aggregates. */
    private List<Order> hydrate(List<Header> headers) {
        if (headers.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = headers.stream().map(Header::id).toList();

        Map<UUID, List<OrderItem>> items = new HashMap<>();
        jdbc.sql("SELECT order_id, product_id, name, image_url, unit_price, quantity, line_total, store_id "
                        + "FROM order_items WHERE order_id IN (:ids) ORDER BY order_id, line_no").param("ids", ids)
                .query((rs, i) -> {
                    items.computeIfAbsent(Sql.uuid(rs, "order_id"), k -> new ArrayList<>())
                            .add(new OrderItem(rs.getLong("product_id"), rs.getString("name"), rs.getString("image_url"),
                                    rs.getBigDecimal("unit_price"), rs.getInt("quantity"),
                                    rs.getBigDecimal("line_total"), Sql.uuid(rs, "store_id")));
                    return 0;
                }).list();

        Map<UUID, List<ShipmentRow>> shipments = new HashMap<>();
        jdbc.sql("SELECT id, order_id, store_id, store_name, status, tracking_number, subtotal FROM shipments "
                        + "WHERE order_id IN (:ids) ORDER BY order_id, position").param("ids", ids)
                .query((rs, i) -> {
                    shipments.computeIfAbsent(Sql.uuid(rs, "order_id"), k -> new ArrayList<>())
                            .add(new ShipmentRow(Sql.uuid(rs, "id"), Sql.uuid(rs, "order_id"), Sql.uuid(rs, "store_id"),
                                    rs.getString("store_name"), OrderStatus.valueOf(rs.getString("status")),
                                    rs.getString("tracking_number"), rs.getBigDecimal("subtotal")));
                    return 0;
                }).list();

        Map<UUID, List<StatusChange>> orderHistory = new HashMap<>();
        Map<UUID, List<StatusChange>> shipmentHistory = new HashMap<>();
        jdbc.sql("SELECT order_id, shipment_id, status, changed_at, note, changed_by FROM status_history "
                        + "WHERE order_id IN (:ids) ORDER BY id").param("ids", ids)
                .query((rs, i) -> {
                    StatusChange change = new StatusChange(OrderStatus.valueOf(rs.getString("status")),
                            Sql.instant(rs, "changed_at"), rs.getString("note"), Sql.uuid(rs, "changed_by"));
                    UUID shipmentId = Sql.uuid(rs, "shipment_id");
                    if (shipmentId == null) {
                        orderHistory.computeIfAbsent(Sql.uuid(rs, "order_id"), k -> new ArrayList<>()).add(change);
                    } else {
                        shipmentHistory.computeIfAbsent(shipmentId, k -> new ArrayList<>()).add(change);
                    }
                    return 0;
                }).list();

        List<Order> orders = new ArrayList<>();
        for (Header h : headers) {
            List<Shipment> built = new ArrayList<>();
            for (ShipmentRow s : shipments.getOrDefault(h.id(), List.of())) {
                built.add(new Shipment(s.id(), s.storeId(), s.storeName(), s.status(), s.trackingNumber(), s.subtotal(),
                        shipmentHistory.getOrDefault(s.id(), List.of())));
            }
            orders.add(new Order(h.id(), h.orderNumber(), h.userId(), h.status(), h.paymentMethod(),
                    items.getOrDefault(h.id(), List.of()), built, h.address(), h.note(), h.subtotal(), h.shippingFee(),
                    h.total(), h.currency(), orderHistory.getOrDefault(h.id(), List.of()), h.createdAt(),
                    h.updatedAt(), h.version()));
        }
        return orders;
    }
}
