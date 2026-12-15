package com.example.trunganhcar.dto;

import com.example.trunganhcar.entity.Trip;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConflictingTripDto {
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime pickupTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime busyUntil;

    public static ConflictingTripDto fromEntity(Trip trip) {
        if (trip == null) return null;
        return ConflictingTripDto.builder()
                .pickupTime(trip.getPickupTime())
                .busyUntil(trip.getBusyUntil())
                .build();
    }
}

