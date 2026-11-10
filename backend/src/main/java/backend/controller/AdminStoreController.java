package backend.controller;

import backend.dto.PageResponse;
import backend.dto.StoreResponse;
import backend.dto.StoreStatusRequest;
import backend.model.StoreStatus;
import backend.security.CurrentUser;
import backend.service.StoreService;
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

/** Administrator store approvals (ADMIN only). */
@RestController
@RequestMapping("/api/v1/admin/stores")
@Tag(name = "Admin - Stores", description = "Approve, reject and suspend vendor stores")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStoreController {

    private final StoreService storeService;

    public AdminStoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @GetMapping
    @Operation(summary = "List stores, newest first (filter by status, e.g. PENDING for the approval queue)")
    public PageResponse<StoreResponse> list(
            @RequestParam(required = false) StoreStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return storeService.listAll(status, page, size);
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Approve (ACTIVE), reject, suspend or reinstate a store",
            description = "Approving grants the owner the VENDOR role (effective after their next login or token refresh). "
                    + "Suspending or rejecting removes the role, hides the store's products and signs the owner out.")
    @ApiResponse(responseCode = "404", description = "Store not found")
    @ApiResponse(responseCode = "409", description = "Move not allowed from the current status")
    public StoreResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                      @Valid @RequestBody StoreStatusRequest request) {
        return storeService.changeStatus(id, request.status(), request.note(), CurrentUser.id(jwt));
    }
}
