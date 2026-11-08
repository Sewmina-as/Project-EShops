package backend.dto;

import backend.model.Banner;
import backend.model.BannerPlacement;

import java.time.Instant;

/** API representation of a banner. */
public record BannerResponse(
        Long id,
        BannerPlacement placement,
        String badge,
        String title,
        String subtitle,
        String buttonText,
        String linkUrl,
        String imageUrl,
        String backgroundColor,
        int displayOrder,
        boolean active,
        Instant startsAt,
        Instant endsAt) {

    public static BannerResponse from(Banner b) {
        return new BannerResponse(b.id(), b.placement(), b.badge(), b.title(), b.subtitle(), b.buttonText(),
                b.linkUrl(), b.imageUrl(), b.backgroundColor(), b.displayOrder(), b.active(), b.startsAt(), b.endsAt());
    }
}
