package backend.repository.jdbc;

import backend.model.Banner;
import backend.model.BannerPlacement;
import backend.repository.BannerRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** PostgreSQL implementation of {@link BannerRepository}. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "postgres")
public class JdbcBannerRepository implements BannerRepository {

    private static final String COLUMNS = "id, placement, badge, title, subtitle, button_text, link_url, image_url, "
            + "background_color, display_order, active, starts_at, ends_at";

    private static final RowMapper<Banner> MAPPER = (rs, i) -> new Banner(rs.getLong("id"),
            BannerPlacement.valueOf(rs.getString("placement")), rs.getString("badge"), rs.getString("title"),
            rs.getString("subtitle"), rs.getString("button_text"), rs.getString("link_url"),
            rs.getString("image_url"), rs.getString("background_color"), rs.getInt("display_order"),
            rs.getBoolean("active"), Sql.instant(rs, "starts_at"), Sql.instant(rs, "ends_at"));

    private final JdbcClient jdbc;

    public JdbcBannerRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Banner> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM banners ORDER BY id").query(MAPPER).list();
    }

    @Override
    public Optional<Banner> findById(Long id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM banners WHERE id = :id").param("id", id).query(MAPPER).optional();
    }

    @Override
    public Banner insert(Banner b) {
        Long id = jdbc.sql("INSERT INTO banners (placement, badge, title, subtitle, button_text, link_url, image_url, "
                        + "background_color, display_order, active, starts_at, ends_at) VALUES (:placement, :badge, "
                        + ":title, :subtitle, :button, :link, :image, :color, :ord, :active, :starts, :ends) RETURNING id")
                .param("placement", b.placement().name()).param("badge", b.badge()).param("title", b.title())
                .param("subtitle", b.subtitle()).param("button", b.buttonText()).param("link", b.linkUrl())
                .param("image", b.imageUrl()).param("color", b.backgroundColor()).param("ord", b.displayOrder())
                .param("active", b.active()).param("starts", Sql.ts(b.startsAt())).param("ends", Sql.ts(b.endsAt()))
                .query(Long.class).single();
        return b.withId(id);
    }

    @Override
    public boolean update(Banner b) {
        return jdbc.sql("UPDATE banners SET placement = :placement, badge = :badge, title = :title, "
                        + "subtitle = :subtitle, button_text = :button, link_url = :link, image_url = :image, "
                        + "background_color = :color, display_order = :ord, active = :active, starts_at = :starts, "
                        + "ends_at = :ends WHERE id = :id")
                .param("placement", b.placement().name()).param("badge", b.badge()).param("title", b.title())
                .param("subtitle", b.subtitle()).param("button", b.buttonText()).param("link", b.linkUrl())
                .param("image", b.imageUrl()).param("color", b.backgroundColor()).param("ord", b.displayOrder())
                .param("active", b.active()).param("starts", Sql.ts(b.startsAt())).param("ends", Sql.ts(b.endsAt()))
                .param("id", b.id()).update() == 1;
    }

    @Override
    public boolean deleteById(Long id) {
        return jdbc.sql("DELETE FROM banners WHERE id = :id").param("id", id).update() == 1;
    }
}
