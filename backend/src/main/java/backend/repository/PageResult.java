package backend.repository;

import java.util.List;

/**
 * One page of results plus the total number of matches (what a SQL implementation gets from
 * LIMIT/OFFSET and COUNT).
 *
 * @param items      the page content
 * @param totalItems number of matches across all pages
 */
public record PageResult<T>(List<T> items, long totalItems) {
}
