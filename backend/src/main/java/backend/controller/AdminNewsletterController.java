package backend.controller;

import backend.dto.PageResponse;
import backend.dto.SubscriberResponse;
import backend.model.SubscriberStatus;
import backend.service.NewsletterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Administrator view of newsletter subscribers (ADMIN only). Contains personal data: do not export casually. */
@RestController
@RequestMapping("/api/v1/admin/newsletter")
@Tag(name = "Admin - Newsletter", description = "Subscriber overview")
@PreAuthorize("hasRole('ADMIN')")
public class AdminNewsletterController {

    private final NewsletterService newsletterService;

    public AdminNewsletterController(NewsletterService newsletterService) {
        this.newsletterService = newsletterService;
    }

    @GetMapping("/subscribers")
    @Operation(summary = "List subscribers, newest first (filter by status)")
    public PageResponse<SubscriberResponse> list(
            @RequestParam(required = false) SubscriberStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return newsletterService.list(status, page, size);
    }
}
