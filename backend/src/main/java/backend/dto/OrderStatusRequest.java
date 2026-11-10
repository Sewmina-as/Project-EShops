package backend.dto;

import backend.model.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Admin request to move an order to the next status. */
public record OrderStatusRequest(@NotNull OrderStatus status, @Size(max = 200) String note) {
}
