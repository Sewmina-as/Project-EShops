package backend.controller;

import backend.dto.PaymentCheckoutResponse;
import backend.dto.PaymentResponse;
import backend.security.CurrentUser;
import backend.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Online payment endpoints. The customer-facing ones need a token; the PayHere notify endpoint is public
 * (PayHere's servers call it) and is protected by signature, merchant id and amount verification instead.
 */
@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "PayHere online payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/orders/{orderId}/checkout")
    @Operation(summary = "Get the signed PayHere checkout form for an unpaid online order",
            description = "Build an HTML form with method POST, action = checkoutUrl and one hidden input per field, then submit it.")
    @ApiResponse(responseCode = "404", description = "Not your order")
    @ApiResponse(responseCode = "409", description = "Order is not waiting for an online payment")
    public PaymentCheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return paymentService.startCheckout(CurrentUser.id(jwt), orderId);
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Payment attempts of one of my orders")
    public List<PaymentResponse> forOrder(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return paymentService.listForOrder(CurrentUser.id(jwt), orderId);
    }

    @PostMapping(path = "/payhere/notify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @SecurityRequirements
    @Operation(summary = "PayHere server notification (called by PayHere, not by the storefront)",
            description = "Verified by md5sig, merchant id, order reference, amount and currency.")
    @ApiResponse(responseCode = "200", description = "Notification processed (also for duplicates)")
    @ApiResponse(responseCode = "400", description = "Invalid or forged notification")
    public ResponseEntity<Void> notifyPayment(@RequestParam Map<String, String> params, HttpServletRequest request) {
        paymentService.handleNotification(params, request.getRemoteAddr());
        return ResponseEntity.ok().build();
    }
}
