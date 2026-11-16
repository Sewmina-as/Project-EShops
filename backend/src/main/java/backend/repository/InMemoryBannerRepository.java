package backend.repository;

import backend.model.Banner;
import backend.model.BannerPlacement;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

/** Temporary in-memory banner store seeded with the three banners of the storefront design. */
@Repository
@ConditionalOnProperty(prefix = "app", name = "persistence", havingValue = "memory", matchIfMissing = true)
public class InMemoryBannerRepository implements BannerRepository {

    private final ConcurrentSkipListMap<Long, Banner> byId = new ConcurrentSkipListMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public InMemoryBannerRepository() {
        insert(new Banner(null, BannerPlacement.HERO, "NEW ARRIVALS", "Latest Gadgets For a Smarter You",
                "Up to 40% Off on Electronics", "Shop Now", "/category/electronics",
                "https://picsum.photos/seed/banner-hero/1200/500", "#EEF2FF", 1, true, null, null));
        insert(new Banner(null, BannerPlacement.PROMO, "LIMITED TIME OFFER", "Up to 50% Off",
                "On Fashion Collection", "Shop Fashion", "/category/fashion",
                "https://picsum.photos/seed/banner-fashion/600/300", "#FDF2E9", 1, true, null, null));
        insert(new Banner(null, BannerPlacement.PROMO, "BEST DEALS", "Home & Kitchen Essentials",
                "Up to 40% Off", "Shop Now", "/category/home-living",
                "https://picsum.photos/seed/banner-home/600/300", "#EAF1FB", 2, true, null, null));
    }

    @Override
    public List<Banner> findAll() {
        return List.copyOf(byId.values());
    }

    @Override
    public Optional<Banner> findById(Long id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Banner insert(Banner banner) {
        Banner stored = banner.withId(sequence.incrementAndGet());
        byId.put(stored.id(), stored);
        return stored;
    }

    @Override
    public boolean update(Banner banner) {
        return byId.replace(banner.id(), banner) != null;
    }

    @Override
    public boolean deleteById(Long id) {
        return byId.remove(id) != null;
    }
}
