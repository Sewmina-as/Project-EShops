package backend.controller;

import backend.dto.MessageResponse;
import backend.dto.SubscribeRequest;
import backend.dto.TokenRequest;
import backend.service.NewsletterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public newsletter endpoints (double opt-in). Rate limited per client IP. */
@RestController
@RequestMapping("/api/v1/newsletter")
@Tag(name = "Newsletter", description = "Subscribe, confirm and unsubscribe")
@SecurityRequirements
public class NewsletterController {

    private final NewsletterService newsletterService;

    public NewsletterController(NewsletterService newsletterService) {
        this.newsletterService = newsletterService;
    }

    @PostMapping("/subscribers")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Sign up; a confirmation email is sent",
            description = "The answer is identical whether or not the address was already known.")
    @ApiResponse(responseCode = "202", description = "Accepted")
    public MessageResponse subscribe(@Valid @RequestBody SubscribeRequest request) {
        newsletterService.subscribe(request.email());
        return new MessageResponse("If the address is valid, a confirmation email is on its way.");
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Confirm a subscription with the emailed token")
    @ApiResponse(responseCode = "400", description = "Token invalid, expired or already used")
    public void confirm(@Valid @RequestBody TokenRequest request) {
        newsletterService.confirm(request.token());
    }

    @PostMapping("/unsubscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unsubscribe with the token from a newsletter email")
    @ApiResponse(responseCode = "400", description = "Token invalid")
    public void unsubscribe(@Valid @RequestBody TokenRequest request) {
        newsletterService.unsubscribe(request.token());
    }
}
