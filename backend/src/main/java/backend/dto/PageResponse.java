package backend.dto;

import java.util.List;

/**
 * Standard envelope for paged lists.
 *
 * @param items      the page content
 * @param page       zero-based page index
 * @param size       requested page size
 * @param totalItems total matches across all pages
 * @param totalPages number of pages
 * @param hasNext    true if another page exists
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages, boolean hasNext) {

    /** Builds the envelope and derives the page counters. */
    public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalItems) {
        int totalPages = (int) ((totalItems + size - 1) / size);
        return new PageResponse<>(items, page, size, totalItems, totalPages, page + 1 < totalPages);
    }
}
