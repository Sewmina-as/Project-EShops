package backend.controller;

import backend.dto.OrderResponse;
import backend.dto.OrderSummaryResponse;
import backend.dto.PageResponse;
import backend.dto.PlaceOrderRequest;
import backend.security.CurrentUser;
import backend.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/**
 * Checkout and order history of the signed-in user. Orders of other users are indistinguishable from
 * non-existent ones (404). Responses are never cached.
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Place and track orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Place an order from the cart",
            description = "Requires an Idempotency-Key header (8-64 chars: letters, digits, '-', '_'). Generate one "
                    + "per checkout attempt and reuse it when retrying: the original order is returned (200, header "
                    + "Idempotent-Replay: true) instead of creating a second one.")
    @ApiResponse(responseCode = "201", description = "Order created")
    @ApiResponse(responseCode = "200", description = "Replay of an earlier identical request")
    @ApiResponse(responseCode = "400", description = "Empty cart, invalid address or missing/invalid key")
    @ApiResponse(responseCode = "409", description = "Stock ran out, or key reused for a different request")
    public ResponseEntity<OrderResponse> place(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Unique key for this checkout attempt")
            @RequestHeader("Idempotency-Key") @Pattern(regexp = "^[A-Za-z0-9_-]{8,64}$",
                    message = "must be 8-64 characters: letters, digits, '-' or '_'") String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request) {

        OrderService.PlacedOrder placed = orderService.placeOrder(CurrentUser.id(jwt), idempotencyKey, request);
        if (placed.replay()) {
            return ResponseEntity.ok().header("Idempotent-Replay", "true").body(placed.order());
        }
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(placed.order().id()).toUri();
        return ResponseEntity.created(location).body(placed.order());
    }

    @GetMapping
    @Operation(summary = "My orders, newest first")
    public PageResponse<OrderSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size) {
        return orderService.listMine(CurrentUser.id(jwt), page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "One of my orders with items and status history")
    @ApiResponse(responseCode = "404", description = "No such order for this user")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return orderService.getMine(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel my order (only while pending payment or confirmed)")
    @ApiResponse(responseCode = "404", description = "No such order for this user")
    @ApiResponse(responseCode = "409", description = "The order can no longer be cancelled")
    public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return orderService.cancelMine(CurrentUser.id(jwt), id);
    }
}
