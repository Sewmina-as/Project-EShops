package backend.model;

import java.time.Instant;

/**
 * A marketing banner shown on the storefront.
 *
 * @param id              unique id (null before the first save)
 * @param placement       HERO or PROMO area
 * @param badge           small label such as "NEW ARRIVALS", may be null
 * @param title           headline
 * @param subtitle        supporting line, may be null
 * @param buttonText      call-to-action label
 * @param linkUrl         site-relative path the button opens (validated; never an absolute or script URL)
 * @param imageUrl        banner image
 * @param backgroundColor hex colour such as {@code #FDF2E9}, may be null
 * @param displayOrder    ascending sort position within the placement
 * @param active          master on/off switch
 * @param startsAt        optional start of the visibility window
 * @param endsAt          optional end of the visibility window
 */
public record Banner(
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

    /** @return true if the banner is switched on and {@code now} lies inside its optional window */
    public boolean isLiveAt(Instant now) {
        return active
                && (startsAt == null || !now.isBefore(startsAt))
                && (endsAt == null || now.isBefore(endsAt));
    }

    /** @return a copy carrying the given id */
    public Banner withId(Long newId) {
        return new Banner(newId, placement, badge, title, subtitle, buttonText, linkUrl, imageUrl, backgroundColor,
                displayOrder, active, startsAt, endsAt);
    }
}
