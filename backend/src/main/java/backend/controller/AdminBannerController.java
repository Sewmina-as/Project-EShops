package backend.controller;

import backend.dto.BannerRequest;
import backend.dto.BannerResponse;
import backend.service.BannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/** Administrator banner management (ADMIN only). */
@RestController
@RequestMapping("/api/v1/admin/banners")
@Tag(name = "Admin - Banners", description = "Create, edit and delete banners")
@PreAuthorize("hasRole('ADMIN')")
public class AdminBannerController {

    private final BannerService bannerService;

    public AdminBannerController(BannerService bannerService) {
        this.bannerService = bannerService;
    }

    @GetMapping
    @Operation(summary = "List all banners including switched-off and expired ones")
    public List<BannerResponse> list() {
        return bannerService.listAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one banner")
    @ApiResponse(responseCode = "404", description = "Banner not found")
    public BannerResponse get(@PathVariable @Positive Long id) {
        return bannerService.get(id);
    }

    @PostMapping
    @Operation(summary = "Create a banner")
    @ApiResponse(responseCode = "201", description = "Created")
    public ResponseEntity<BannerResponse> create(@Valid @RequestBody BannerRequest request) {
        BannerResponse created = bannerService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a banner")
    @ApiResponse(responseCode = "404", description = "Banner not found")
    public BannerResponse update(@PathVariable @Positive Long id, @Valid @RequestBody BannerRequest request) {
        return bannerService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a banner")
    @ApiResponse(responseCode = "404", description = "Banner not found")
    public void delete(@PathVariable @Positive Long id) {
        bannerService.delete(id);
    }
}
