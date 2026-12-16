package com.example.trunganhcar.dto;

import java.util.List;

public record DriverTripHistoryResponse(List<TripResponse> trips, int page, int size,
                                        long totalTrips, boolean hasNext) {}
