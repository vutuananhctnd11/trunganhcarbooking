package com.example.trunganhcar.dto;

import com.example.trunganhcar.enums.TripStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DriverPersonalScheduleResponse(
        DriverScheduleResponse.DriverSummaryDto driver,
        @JsonProperty("selected_date") String selectedDate,
        @JsonProperty("busy_trips") List<TripItem> busyTrips,
        @JsonProperty("available_slots") List<String> availableSlots
) {
    public record TripItem(
            @JsonProperty("trip_code") String tripCode,
            String route,
            @JsonProperty("time_display") String timeDisplay,
            @JsonProperty("start_time") @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime startTime,
            @JsonProperty("tralvel_time") String tralvelTime,
            @JsonProperty("busy_until") @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime busyUntil,
            @JsonProperty("customer_name") String customerName,
            @JsonProperty("customer_phone") String customerPhone,
            @JsonProperty("zalo_url") String zaloUrl,
            @JsonProperty("estimated_price") BigDecimal estimatedPrice,
            TripStatus status,
            @JsonProperty("status_description") String statusDescription
    ) {}
}
