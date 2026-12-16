package com.example.trunganhcar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

public record TripReviewResponse(
        String tripCode,
        @JsonInclude(JsonInclude.Include.ALWAYS) ReviewResponse review
) {}
