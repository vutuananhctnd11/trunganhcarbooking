package com.example.trunganhcar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public record DriverReviewsResponse(
        Long driverId,
        DriverProfile driver,
        @JsonInclude(JsonInclude.Include.ALWAYS) BigDecimal averageRating,
        long totalReviews,
        int page,
        int size,
        List<FeaturedReviewResponse> reviews,
        @JsonInclude(JsonInclude.Include.ALWAYS) FeaturedReviewResponse featuredReview
) {
    public record DriverProfile(Long id, String fullName, String avatarUrl, String bio,
                                Integer experienceYears, String vehicleModel) {}
}
