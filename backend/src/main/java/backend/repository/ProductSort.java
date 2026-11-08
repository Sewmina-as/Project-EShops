package backend.repository;

/** Sort orders offered by the product list. Every order falls back to id so paging is stable. */
public enum ProductSort {
    NEWEST,
    PRICE_ASC,
    PRICE_DESC,
    RATING,
    POPULAR,
    NAME_ASC
}
