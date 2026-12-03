package backend.controller;

import backend.security.CurrentUser;
import backend.service.DevPaymentSimulator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** <b>DEV PROFILE ONLY.</b> Simulates PayHere paying (or failing) one of the caller's orders. Absent in prod. */
@RestController
@Profile("dev & !prod")
@RequestMapping("/api/v1/dev/payments")
@Tag(name = "Dev tools", description = "Only available in the dev profile")
public class DevPaymentController {

    private final DevPaymentSimulator simulator;

    public DevPaymentController(DevPaymentSimulator simulator) {
        this.simulator = simulator;
    }

    @PostMapping("/orders/{orderId}/simulate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Simulate a PayHere notification for my order (result: SUCCESS, FAILED, CANCELLED)")
    public void simulate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId,
                         @RequestParam(defaultValue = "SUCCESS") DevPaymentSimulator.Result result,
                         HttpServletRequest request) {
        simulator.simulate(CurrentUser.id(jwt), orderId, result, request.getRemoteAddr());
    }
}
