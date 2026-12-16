package com.example.trunganhcar.dto;

import com.example.trunganhcar.enums.TripStatus;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DriverTripUpdateRequest(
        TripStatus status,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal estimatedPrice,
        LocalDateTime pickupTime,
        @JsonAlias("busy_until") LocalDateTime busyUntil
) {}
