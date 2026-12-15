package com.example.trunganhcar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public record DriverReviewsResponse(
        Long driverId,
        @JsonInclude(JsonInclude.Include.ALWAYS) BigDecimal averageRating,
        long totalReviews,
        int page,
        int size,
        List<ReviewResponse> reviews
) {}
