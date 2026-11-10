package backend.controller;

import backend.dto.PageResponse;
import backend.dto.ShipmentStatusRequest;
import backend.dto.VendorOrderResponse;
import backend.dto.VendorOrderSummaryResponse;
import backend.model.OrderStatus;
import backend.security.CurrentUser;
import backend.service.VendorOrderService;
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

/** A vendor's order work (VENDOR role and an ACTIVE store): their shipments only. Responses are never cached. */
@RestController
@RequestMapping("/api/v1/vendor/orders")
@Tag(name = "Vendor - Orders", description = "Fulfil my shipments")
@PreAuthorize("hasRole('VENDOR')")
public class VendorOrderController {

    private final VendorOrderService vendorOrders;

    public VendorOrderController(VendorOrderService vendorOrders) {
        this.vendorOrders = vendorOrders;
    }

    @GetMapping
    @Operation(summary = "My shipments, newest first (filter by shipment status)")
    public PageResponse<VendorOrderSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return vendorOrders.list(CurrentUser.id(jwt), status, page, size);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "My part of an order: items, delivery details and shipment history")
    @ApiResponse(responseCode = "404", description = "The order has no shipment of my store")
    public VendorOrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return vendorOrders.get(CurrentUser.id(jwt), orderId);
    }

    @PutMapping("/{orderId}/shipments/{shipmentId}/status")
    @Operation(summary = "Move my shipment: PROCESSING, SHIPPED (with optional tracking number), DELIVERED or CANCELLED")
    @ApiResponse(responseCode = "400", description = "Target status not allowed for shipments")
    @ApiResponse(responseCode = "404", description = "Not my shipment")
    @ApiResponse(responseCode = "409", description = "Move not allowed from the current status")
    public VendorOrderResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
                                            @PathVariable UUID shipmentId,
                                            @Valid @RequestBody ShipmentStatusRequest request) {
        return vendorOrders.changeStatus(CurrentUser.id(jwt), orderId, shipmentId, request);
    }
}
