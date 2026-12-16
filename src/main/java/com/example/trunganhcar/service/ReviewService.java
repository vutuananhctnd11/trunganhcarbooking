package com.example.trunganhcar.service;

import com.example.trunganhcar.dto.DriverReviewsResponse;
import com.example.trunganhcar.dto.FeaturedReviewResponse;
import com.example.trunganhcar.dto.ReviewResponse;
import com.example.trunganhcar.dto.TripReviewResponse;
import com.example.trunganhcar.entity.Trip;
import com.example.trunganhcar.enums.TripStatus;
import com.example.trunganhcar.exception.CustomException;
import com.example.trunganhcar.exception.ErrorCode;
import com.example.trunganhcar.repository.DriverRepository;
import com.example.trunganhcar.repository.TripReviewRepository;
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

    public DriverReviewsResponse getDriverReviews(Long driverId, int page, int size, boolean includeComments) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "page phải từ 0 và size phải từ 1 đến 50.");
        }
        requireVisibleDriver(driverId, includeComments);

        var stats = reviews.getDriverReviewStats(driverId);
        PageRequest request = PageRequest.of(page, size);
        List<ReviewResponse> entries = request.getOffset() >= stats.getTotalReviews()
                ? List.of()
                : reviews.findDriverReviews(driverId, request).stream()
                        .map(entry -> new ReviewResponse(entry.getRating(),
                                includeComments ? entry.getComment() : null, entry.getReviewedAt()))
                        .toList();
        BigDecimal average = stats.getAverageRating() == null ? null
                : BigDecimal.valueOf(stats.getAverageRating()).setScale(2, RoundingMode.HALF_UP);
        return new DriverReviewsResponse(driverId, average, stats.getTotalReviews(), page, size, entries);
    }

    public List<FeaturedReviewResponse> getFeaturedReviews(Long driverId, int limit, boolean includeComments) {
        if (limit < 1 || limit > 10) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "limit phải từ 1 đến 10.");
        }
        boolean showComments = driverId != null && includeComments;
        if (driverId != null) {
            requireVisibleDriver(driverId, showComments);
        }

        return reviews.findFeaturedReviews(driverId, showComments, PageRequest.of(0, limit)).stream()
                .map(entry -> new FeaturedReviewResponse(entry.getDriverId(), entry.getDriverName(),
                        entry.getRating(), showComments ? entry.getComment() : null, entry.getReviewedAt()))
                .toList();
    }

    private void requireVisibleDriver(Long driverId, boolean includeComments) {
        drivers.findById(driverId)
                .filter(driver -> includeComments || driver.isAvailableForBooking())
                .orElseThrow(() -> new CustomException(ErrorCode.DRIVER_NOT_FOUND));
    }
}
