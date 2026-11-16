package backend.repository.jdbc;

import backend.model.Store;
import backend.model.StoreStatus;
import backend.repository.PageResult;
import backend.repository.StoreRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL implementation of {@link StoreRepository}; slug and owner are protected by UNIQUE constraints. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcStoreRepository implements StoreRepository {

    private static final String COLUMNS = "id, slug, name, description, owner_user_id, status, created_at, updated_at";

    private static final RowMapper<Store> MAPPER = (rs, i) -> new Store(Sql.uuid(rs, "id"), rs.getString("slug"),
            rs.getString("name"), rs.getString("description"), Sql.uuid(rs, "owner_user_id"),
            StoreStatus.valueOf(rs.getString("status")), Sql.instant(rs, "created_at"), Sql.instant(rs, "updated_at"));

    private final JdbcClient jdbc;

    public JdbcStoreRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Store> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM stores WHERE id = :id").param("id", id).query(MAPPER).optional();
    }

    @Override
    public Optional<Store> findBySlug(String slug) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM stores WHERE slug = :slug").param("slug", slug)
                .query(MAPPER).optional();
    }

    @Override
    public Optional<Store> findByOwner(UUID ownerUserId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM stores WHERE owner_user_id = :owner").param("owner", ownerUserId)
                .query(MAPPER).optional();
    }

    @Override
    public List<Store> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM stores ORDER BY created_at, id").query(MAPPER).list();
    }

    @Override
    public InsertResult insert(Store store) {
        Store toStore = store.id() == null ? store.withId(UUID.randomUUID()) : store;
        try {
            jdbc.sql("INSERT INTO stores (" + COLUMNS + ") VALUES (:id, :slug, :name, :description, :owner, :status, "
                            + ":created, :updated)")
                    .param("id", toStore.id()).param("slug", toStore.slug()).param("name", toStore.name())
                    .param("description", toStore.description()).param("owner", toStore.ownerUserId())
                    .param("status", toStore.status().name()).param("created", Sql.ts(toStore.createdAt()))
                    .param("updated", Sql.ts(toStore.updatedAt())).update();
            return new InsertResult(InsertStatus.INSERTED, toStore);
        } catch (DuplicateKeyException e) {
            boolean ownerHasStore = Boolean.TRUE.equals(jdbc
                    .sql("SELECT EXISTS (SELECT 1 FROM stores WHERE owner_user_id = :owner)")
                    .param("owner", store.ownerUserId()).query(Boolean.class).single());
            return new InsertResult(ownerHasStore ? InsertStatus.OWNER_HAS_STORE : InsertStatus.SLUG_TAKEN, null);
        }
    }

    @Override
    public void update(Store s) {
        jdbc.sql("UPDATE stores SET name = :name, description = :description, status = :status, updated_at = :updated "
                        + "WHERE id = :id")
                .param("name", s.name()).param("description", s.description()).param("status", s.status().name())
                .param("updated", Sql.ts(s.updatedAt())).param("id", s.id()).update();
    }

    @Override
    public PageResult<Store> search(StoreStatus status, int page, int size) {
        String where = status == null ? "" : " WHERE status = :status";
        JdbcClient.StatementSpec count = jdbc.sql("SELECT count(*) FROM stores" + where);
        JdbcClient.StatementSpec rows = jdbc.sql("SELECT " + COLUMNS + " FROM stores" + where
                + " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset");
        if (status != null) {
            count = count.param("status", status.name());
            rows = rows.param("status", status.name());
        }
        long total = count.query(Long.class).single();
        List<Store> items = rows.param("limit", size).param("offset", (long) page * size).query(MAPPER).list();
        return new PageResult<>(items, total);
    }
}
