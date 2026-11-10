package backend.dto;

import backend.model.StoreStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Administrator decision on a store: approve (ACTIVE), reject, suspend or reinstate. */
public record StoreStatusRequest(@NotNull StoreStatus status, @Size(max = 200) String note) {
}
