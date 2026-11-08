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

    /** Cuts page {@code page} (zero-based) of {@code size} items out of an already sorted full list. */
    public static <T> PageResult<T> slice(List<T> sortedAll, int page, int size) {
        long total = sortedAll.size();
        long from = (long) page * size;
        if (from >= total) {
            return new PageResult<>(List.of(), total);
        }
        return new PageResult<>(sortedAll.subList((int) from, (int) Math.min(total, from + size)), total);
    }
}
