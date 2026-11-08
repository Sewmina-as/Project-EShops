package backend.service;

import backend.dto.BannerRequest;
import backend.dto.BannerResponse;
import backend.exception.BadRequestException;
import backend.exception.ResourceNotFoundException;
import backend.model.Banner;
import backend.model.BannerPlacement;
import backend.repository.BannerRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;

/** Banner reads (public: only live banners) and management (admin). */
@Service
public class BannerService {

    private static final Comparator<Banner> DISPLAY_ORDER =
            Comparator.comparing(Banner::placement).thenComparingInt(Banner::displayOrder).thenComparing(Banner::id);

    private final BannerRepository banners;
    private final Clock clock;

    public BannerService(BannerRepository banners, Clock clock) {
        this.banners = banners;
        this.clock = clock;
    }

    /** Banners that are switched on and inside their visibility window, optionally for one placement. */
    public List<BannerResponse> listLive(BannerPlacement placement) {
        var now = clock.instant();
        return banners.findAll().stream()
                .filter(b -> b.isLiveAt(now))
                .filter(b -> placement == null || b.placement() == placement)
                .sorted(DISPLAY_ORDER)
                .map(BannerResponse::from)
                .toList();
    }

    /** Every banner, including switched-off and expired ones. */
    public List<BannerResponse> listAll() {
        return banners.findAll().stream().sorted(DISPLAY_ORDER).map(BannerResponse::from).toList();
    }

    public BannerResponse get(Long id) {
        return banners.findById(id).map(BannerResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Banner", id));
    }

    public BannerResponse create(BannerRequest r) {
        return BannerResponse.from(banners.insert(build(null, r)));
    }

    public BannerResponse update(Long id, BannerRequest r) {
        banners.findById(id).orElseThrow(() -> new ResourceNotFoundException("Banner", id));
        Banner updated = build(id, r);
        banners.update(updated);
        return BannerResponse.from(updated);
    }

    public void delete(Long id) {
        if (!banners.deleteById(id)) {
            throw new ResourceNotFoundException("Banner", id);
        }
    }

    private static Banner build(Long id, BannerRequest r) {
        if (r.startsAt() != null && r.endsAt() != null && !r.endsAt().isAfter(r.startsAt())) {
            throw new BadRequestException("endsAt must be after startsAt.");
        }
        return new Banner(id, r.placement(), r.badge(), r.title().trim(), r.subtitle(), r.buttonText().trim(),
                r.linkUrl(), r.imageUrl(), r.backgroundColor(), r.displayOrder() == null ? 0 : r.displayOrder(),
                r.active() == null || r.active(), r.startsAt(), r.endsAt());
    }
}
