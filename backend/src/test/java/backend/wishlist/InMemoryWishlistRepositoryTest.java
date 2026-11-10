package backend.wishlist;

import backend.model.WishlistItem;
import backend.repository.InMemoryWishlistRepository;
import backend.repository.WishlistRepository.AddResult;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests of wishlist storage rules: uniqueness, capacity, ordering. */
class InMemoryWishlistRepositoryTest {

    private final InMemoryWishlistRepository repo = new InMemoryWishlistRepository();
    private final UUID user = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void addIsIdempotentAndRespectsCapacity() {
        assertThat(repo.add(user, 1L, now, 2)).isEqualTo(AddResult.ADDED);
        assertThat(repo.add(user, 1L, now, 2)).isEqualTo(AddResult.ALREADY_PRESENT);
        assertThat(repo.add(user, 2L, now, 2)).isEqualTo(AddResult.ADDED);
        assertThat(repo.add(user, 3L, now, 2)).isEqualTo(AddResult.FULL);
        assertThat(repo.list(user)).hasSize(2);
    }

    @Test
    void listsNewestFirstAndRemoveIsIdempotent() {
        repo.add(user, 1L, now, 10);
        repo.add(user, 2L, now.plusSeconds(1), 10);

        assertThat(repo.list(user)).extracting(WishlistItem::productId).containsExactly(2L, 1L);

        repo.remove(user, 2L);
        repo.remove(user, 2L);
        assertThat(repo.list(user)).extracting(WishlistItem::productId).containsExactly(1L);
        assertThat(repo.list(UUID.randomUUID())).isEmpty();
    }
}
