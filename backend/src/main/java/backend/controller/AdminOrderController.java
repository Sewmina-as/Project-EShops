package backend.controller;

import backend.dto.OrderResponse;
import backend.dto.OrderStatusRequest;
import backend.dto.OrderSummaryResponse;
import backend.dto.PageResponse;
import backend.dto.ShipmentStatusRequest;
import backend.model.OrderStatus;
import backend.security.CurrentUser;
import backend.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Administrator order management (ADMIN only): list all orders and move them through their life cycle. */
@RestController
@RequestMapping("/api/v1/admin/orders")
@Tag(name = "Admin - Orders", description = "Order fulfilment")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @Operation(summary = "List all orders, newest first")
    public PageResponse<OrderSummaryResponse> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.listAll(status, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get any order")
    @ApiResponse(responseCode = "404", description = "Order not found")
    public OrderResponse get(@PathVariable UUID id) {
        return orderService.getAny(id);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Move an order to its next status",
            description = "Allowed: PENDING_PAYMENT to CONFIRMED/CANCELLED, CONFIRMED to PROCESSING/CANCELLED, "
                    + "PROCESSING to SHIPPED/CANCELLED, SHIPPED to DELIVERED. Cancelling releases the reserved stock.")
    @ApiResponse(responseCode = "404", description = "Order not found")
    @ApiResponse(responseCode = "409", description = "Transition not allowed, or order changed concurrently")
    public OrderResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                      @Valid @RequestBody OrderStatusRequest request) {
        return orderService.changeStatus(id, request.status(), request.note(), CurrentUser.id(jwt));
    }

    @PutMapping("/{id}/shipments/{shipmentId}/status")
    @Operation(summary = "Move one shipment (for example the platform's own, or on behalf of a vendor)",
            description = "Targets: PROCESSING, SHIPPED, DELIVERED, CANCELLED. The order's overall status follows from its shipments.")
    @ApiResponse(responseCode = "404", description = "Order or shipment not found")
    @ApiResponse(responseCode = "409", description = "Move not allowed, or order changed concurrently")
    public OrderResponse changeShipmentStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                              @PathVariable UUID shipmentId,
                                              @Valid @RequestBody ShipmentStatusRequest request) {
        return orderService.changeShipmentStatusAsAdmin(id, shipmentId, request.status(), request.note(),
                request.trackingNumber(), CurrentUser.id(jwt));
    }
}
