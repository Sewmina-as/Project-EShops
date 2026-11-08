package backend.repository;

import backend.model.Banner;

import java.util.List;
import java.util.Optional;

/** Storage abstraction for banners. */
public interface BannerRepository {

    List<Banner> findAll();

    Optional<Banner> findById(Long id);

    /** Stores a new banner and returns it with its assigned id. */
    Banner insert(Banner banner);

    /** @return false if no banner has this id */
    boolean update(Banner banner);

    /** @return true if a banner was removed */
    boolean deleteById(Long id);
}
