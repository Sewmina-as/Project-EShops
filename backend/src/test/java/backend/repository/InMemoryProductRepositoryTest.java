package backend.repository;

import backend.model.Product;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests of the in-memory search: filtering, text search, sorting and paging. */
class InMemoryProductRepositoryTest {

    private final InMemoryProductRepository repo = new InMemoryProductRepository(Clock.systemUTC());

    private static ProductSearchQuery query(String q, Long category, BigDecimal min, BigDecimal max, Double rating,
                                            Boolean featured, boolean inStock, Boolean active, ProductSort sort,
                                            int page, int size) {
        return new ProductSearchQuery(q, category, min, max, rating, featured, inStock, active, sort, page, size, null);
    }

    private static ProductSearchQuery publicQuery(ProductSort sort, int page, int size) {
        return query(null, null, null, null, null, null, false, true, sort, page, size);
    }

    @Test
    void publicSearchHidesInactiveProducts() {
        PageResult<Product> all = repo.search(publicQuery(ProductSort.NEWEST, 0, 100));

        assertThat(all.items()).allMatch(Product::active);
        assertThat(all.items()).noneMatch(p -> p.name().equals("Discontinued Radio"));
        assertThat(all.totalItems()).isEqualTo(30);
    }

    @Test
    void adminSearchWithNullActiveSeesEverything() {
        PageResult<Product> all = repo.search(query(null, null, null, null, null, null, false, null,
                ProductSort.NEWEST, 0, 100));
        assertThat(all.totalItems()).isEqualTo(31);
    }

    @Test
    void pagesAreConsistentAndOutOfRangeIsEmpty() {
        PageResult<Product> first = repo.search(publicQuery(ProductSort.NEWEST, 0, 12));
        PageResult<Product> last = repo.search(publicQuery(ProductSort.NEWEST, 2, 12));
        PageResult<Product> beyond = repo.search(publicQuery(ProductSort.NEWEST, 3, 12));

        assertThat(first.items()).hasSize(12);
        assertThat(last.items()).hasSize(6);   // 30 active products: 12 + 12 + 6
        assertThat(beyond.items()).isEmpty();
        assertThat(beyond.totalItems()).isEqualTo(30);
    }

    @Test
    void sortsByPriceBothWays() {
        List<Product> asc = repo.search(publicQuery(ProductSort.PRICE_ASC, 0, 100)).items();
        List<Product> desc = repo.search(publicQuery(ProductSort.PRICE_DESC, 0, 100)).items();

        assertThat(asc).isSortedAccordingTo((a, b) -> a.price().compareTo(b.price()));
        assertThat(desc).isSortedAccordingTo((a, b) -> b.price().compareTo(a.price()));
    }

    @Test
    void newestPutsHighestIdFirst() {
        List<Product> items = repo.search(publicQuery(ProductSort.NEWEST, 0, 3)).items();
        assertThat(items.get(0).id()).isGreaterThan(items.get(1).id());
    }

    @Test
    void popularSortsBySoldCount() {
        List<Product> items = repo.search(publicQuery(ProductSort.POPULAR, 0, 100)).items();
        assertThat(items).isSortedAccordingTo((a, b) -> Integer.compare(b.soldCount(), a.soldCount()));
    }

    @Test
    void filtersByCategoryPriceRatingFeaturedAndStock() {
        assertThat(repo.search(query(null, 2L, null, null, null, null, false, true, ProductSort.NEWEST, 0, 100)).items())
                .isNotEmpty().allMatch(p -> p.categoryId() == 2L);

        assertThat(repo.search(query(null, null, new BigDecimal("1000"), new BigDecimal("2000"), null, null, false,
                true, ProductSort.NEWEST, 0, 100)).items())
                .isNotEmpty()
                .allMatch(p -> p.price().compareTo(new BigDecimal("1000")) >= 0
                        && p.price().compareTo(new BigDecimal("2000")) <= 0);

        assertThat(repo.search(query(null, null, null, null, 4.6, null, false, true, ProductSort.NEWEST, 0, 100)).items())
                .isNotEmpty().allMatch(p -> p.rating() >= 4.6);

        assertThat(repo.search(query(null, null, null, null, null, true, false, true, ProductSort.NEWEST, 0, 100)).items())
                .hasSize(5).allMatch(Product::featured);

        assertThat(repo.search(query(null, null, null, null, null, null, true, true, ProductSort.NEWEST, 0, 100)).items())
                .noneMatch(p -> p.name().equals("RC Racing Car"));
    }

    @Test
    void textSearchRequiresEveryWordAndIsCaseInsensitive() {
        assertThat(repo.search(query("WIRELESS headphones", null, null, null, null, null, false, true,
                ProductSort.NEWEST, 0, 100)).items())
                .extracting(Product::name).containsExactly("Wireless Headphones");

        assertThat(repo.search(query("velora", null, null, null, null, null, false, true,
                ProductSort.NEWEST, 0, 100)).totalItems()).isGreaterThanOrEqualTo(3);

        assertThat(repo.search(query("nothing-matches-this", null, null, null, null, null, false, true,
                ProductSort.NEWEST, 0, 100)).items()).isEmpty();
    }

    @Test
    void insertAssignsIdAndUpdateReplaces() {
        Product base = repo.findById(1L).orElseThrow();
        Product inserted = repo.insert(new Product(null, "New", null, null, new BigDecimal("5.00"), null, 1L, "/x.png",
                0, 0, 1, 0, false, true, base.createdAt(), base.createdAt(), null));

        assertThat(inserted.id()).isGreaterThan(31L);
        assertThat(repo.update(new Product(inserted.id(), "Renamed", null, null, new BigDecimal("5.00"), null, 1L,
                "/x.png", 0, 0, 1, 0, false, true, base.createdAt(), base.createdAt(), null))).isTrue();
        assertThat(repo.findById(inserted.id()).orElseThrow().name()).isEqualTo("Renamed");
    }

    @Test
    void countsActiveProductsPerCategory() {
        assertThat(repo.countActiveByCategory().get(1L)).isEqualTo(8L); // electronics; the radio is inactive
        assertThat(repo.existsByCategoryId(1L)).isTrue();
        assertThat(repo.existsByCategoryId(999L)).isFalse();
    }

    // ------------------------------------------------------------------ stock reservation

    @Test
    void reserveStockDecrementsStockAndRaisesSoldCount() {
        Product before = repo.findById(1L).orElseThrow();

        assertThat(repo.reserveStock(Map.of(1L, 2))).isEmpty();

        Product after = repo.findById(1L).orElseThrow();
        assertThat(after.stock()).isEqualTo(before.stock() - 2);
        assertThat(after.soldCount()).isEqualTo(before.soldCount() + 2);
    }

    @Test
    void reserveStockIsAllOrNothing() {
        Product product1 = repo.findById(1L).orElseThrow();
        Map<Long, Integer> request = new TreeMap<>();
        request.put(1L, 2);   // available
        request.put(24L, 1);  // RC Racing Car: out of stock
        request.put(31L, 1);  // inactive product

        List<StockShortfall> shortfalls = repo.reserveStock(request);

        assertThat(shortfalls).extracting(StockShortfall::productId).containsExactly(24L, 31L);
        assertThat(shortfalls).allMatch(s -> s.available() == 0);
        assertThat(repo.findById(1L).orElseThrow().stock()).isEqualTo(product1.stock()); // untouched
    }

    @Test
    void releaseStockRestoresReservedUnits() {
        Product before = repo.findById(2L).orElseThrow();
        repo.reserveStock(Map.of(2L, 3));

        repo.releaseStock(Map.of(2L, 3));

        Product after = repo.findById(2L).orElseThrow();
        assertThat(after.stock()).isEqualTo(before.stock());
        assertThat(after.soldCount()).isEqualTo(before.soldCount());
    }
}
