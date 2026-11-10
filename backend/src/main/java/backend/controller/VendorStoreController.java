package backend.controller;

import backend.dto.StoreRequest;
import backend.dto.StoreResponse;
import backend.security.CurrentUser;
import backend.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Store application and profile of the signed-in user. Open to any signed-in user (an applicant does not have the
 * VENDOR role yet); every call only touches the caller's own store.
 */
@RestController
@RequestMapping("/api/v1/vendor/store")
@Tag(name = "Vendor - Store", description = "Apply for a store and manage its profile")
public class VendorStoreController {

    private final StoreService storeService;

    public VendorStoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Apply to open a store (starts PENDING until an administrator approves it)")
    @ApiResponse(responseCode = "409", description = "You already applied, or the name is taken")
    public StoreResponse apply(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody StoreRequest request) {
        return storeService.apply(CurrentUser.id(jwt), request);
    }

    @GetMapping
    @Operation(summary = "My store and its approval status")
    @ApiResponse(responseCode = "404", description = "You have not applied for a store")
    public StoreResponse get(@AuthenticationPrincipal Jwt jwt) {
        return storeService.getMine(CurrentUser.id(jwt));
    }

    @PutMapping
    @Operation(summary = "Update my store's name and description (a rejected store is resubmitted)")
    public StoreResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody StoreRequest request) {
        return storeService.updateMine(CurrentUser.id(jwt), request);
    }
}
