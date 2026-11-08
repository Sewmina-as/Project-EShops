package backend.model;

/**
 * A product category (Electronics, Fashion, ...). Normalised into its own type so names can be
 * renamed in one place and products reference it by id.
 *
 * @param id           unique id (null before the first save)
 * @param slug         URL-safe unique identifier used in public URLs and filters
 * @param name         display name
 * @param imageUrl     icon/image, may be null
 * @param displayOrder ascending sort position in menus
 * @param active       visible in the public catalog
 */
public record Category(Long id, String slug, String name, String imageUrl, int displayOrder, boolean active) {

    /** @return a copy carrying the given id */
    public Category withId(Long newId) {
        return new Category(newId, slug, name, imageUrl, displayOrder, active);
    }
}
