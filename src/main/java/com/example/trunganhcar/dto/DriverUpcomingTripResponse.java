package com.example.trunganhcar.dto;

import com.example.trunganhcar.enums.TripStatus;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

public record DriverUpcomingTripResponse(
        Long id,
        String code,
        String customerName,
        String customerPhone,
        String pickupAddress,
        String dropoffAddress,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime pickupTime,
        long minutesUntilPickup,
        TripStatus status
) {}
