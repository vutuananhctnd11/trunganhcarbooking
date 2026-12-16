package com.example.trunganhcar.service;

import com.example.trunganhcar.dto.DriverReviewsResponse;
import com.example.trunganhcar.dto.FeaturedReviewResponse;
import com.example.trunganhcar.dto.ReviewResponse;
import com.example.trunganhcar.dto.TripReviewResponse;
import com.example.trunganhcar.entity.Driver;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.enums.TripStatus;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.repository.TripReviewRepository;
import com.example.trunganhcar.util.PhoneNumberUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {
    private final TripService tripService;
    private final DriverRepository drivers;
    private final TripReviewRepository reviews;

    public TripReviewResponse getTripReview(String code) {
        Trip trip = tripService.findTripByCode(code);
        ReviewResponse review = trip.getStatus() == TripStatus.COMPLETED
                ? reviews.findById(trip.getId())
                        .filter(entry -> entry.getRating() != null || StringUtils.hasText(entry.getReviewComment()))
                        .map(entry -> new ReviewResponse(entry.getRating(), entry.getReviewComment(), entry.getReviewedAt()))
                        .orElse(null)
                : null;
        return new TripReviewResponse(trip.getCode(), review);
    }

    public DriverReviewsResponse getDriverReviews(Long driverId, int page, int size, boolean canViewInactiveDriver) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "page phải từ 0 và size phải từ 1 đến 50.");
        }
        var driver = requireVisibleDriver(driverId, canViewInactiveDriver);

        var stats = reviews.getDriverReviewStats(driverId);
        PageRequest request = PageRequest.of(page, size);
        List<FeaturedReviewResponse> entries = request.getOffset() >= stats.getTotalReviews()
                ? List.of()
                : reviews.findDriverReviews(driverId, request).stream()
                        .map(entry -> new FeaturedReviewResponse(driverId, driver.getFullName(), entry.getRating(),
                                entry.getComment(), PhoneNumberUtils.mask(entry.getCustomerPhone()), entry.getReviewedAt()))
                        .toList();
        BigDecimal average = stats.getAverageRating() == null ? new BigDecimal("5.00")
                : BigDecimal.valueOf(stats.getAverageRating()).setScale(2, RoundingMode.HALF_UP);
        var profile = new DriverReviewsResponse.DriverProfile(driver.getId(), driver.getFullName(),
                driver.getAvatarUrl(), driver.getBio(), driver.getExperienceYears(), driver.getVehicleModel());
        var featured = stats.getTotalReviews() == 0 ? null
                : reviews.findFeaturedReviews(driverId, canViewInactiveDriver, PageRequest.of(0, 1)).stream()
                        .findFirst().map(this::toFeaturedReview).orElse(null);
        return new DriverReviewsResponse(driverId, profile, average, stats.getTotalReviews(), page, size, entries, featured);
    }

    public List<FeaturedReviewResponse> getFeaturedReviews(Long driverId, int limit, boolean canViewInactiveDriver) {
        if (limit < 1 || limit > 10) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "limit phải từ 1 đến 10.");
        }
        boolean includeInactive = driverId != null && canViewInactiveDriver;
        if (driverId != null) {
            requireVisibleDriver(driverId, includeInactive);
        }

        return reviews.findFeaturedReviews(driverId, includeInactive, PageRequest.of(0, limit)).stream()
                .map(this::toFeaturedReview)
                .toList();
    }

    private FeaturedReviewResponse toFeaturedReview(TripReviewRepository.FeaturedReviewEntry entry) {
        return new FeaturedReviewResponse(entry.getDriverId(), entry.getDriverName(), entry.getRating(),
                entry.getComment(), PhoneNumberUtils.mask(entry.getCustomerPhone()), entry.getReviewedAt());
    }

    private Driver requireVisibleDriver(Long driverId, boolean canViewInactiveDriver) {
        return drivers.findById(driverId)
                .filter(driver -> !driver.isLegacyAdmin())
                .filter(driver -> canViewInactiveDriver || driver.isAvailableForBooking())
                .orElseThrow(() -> new CustomException(ErrorCode.DRIVER_NOT_FOUND));
    }
}
