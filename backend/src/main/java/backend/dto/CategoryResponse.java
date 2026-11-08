package backend.dto;

import backend.model.Category;

/**
 * API representation of a category.
 *
 * @param productCount number of active products in the category
 */
public record CategoryResponse(Long id, String slug, String name, String imageUrl, int displayOrder, boolean active,
                               long productCount) {

    public static CategoryResponse from(Category c, long productCount) {
        return new CategoryResponse(c.id(), c.slug(), c.name(), c.imageUrl(), c.displayOrder(), c.active(), productCount);
    }
}
