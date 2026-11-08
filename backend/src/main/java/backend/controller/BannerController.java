package backend.controller;

import backend.dto.BannerResponse;
import backend.model.BannerPlacement;
import backend.service.BannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Public banner endpoint: returns only banners that are switched on and inside their date window. */
@RestController
@RequestMapping("/api/v1/banners")
@Tag(name = "Banners", description = "Home-page marketing banners")
@SecurityRequirements
public class BannerController {

    private final BannerService bannerService;

    public BannerController(BannerService bannerService) {
        this.bannerService = bannerService;
    }

    @GetMapping
    @Operation(summary = "List live banners", description = "placement: HERO (carousel) or PROMO (tiles); omit for both.")
    public ResponseEntity<List<BannerResponse>> list(@RequestParam(required = false) BannerPlacement placement) {
        return ResponseEntity.ok().cacheControl(CachePolicies.CATALOG).body(bannerService.listLive(placement));
    }
}
