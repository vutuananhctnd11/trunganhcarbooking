package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.ApiResponse;
import com.example.trunganhcar.dto.DriverDailyTripCountDto;
import com.example.trunganhcar.dto.DriverPersonalScheduleResponse;
import com.example.trunganhcar.dto.DriverTripHistoryResponse;
import com.example.trunganhcar.dto.DriverTripUpdateRequest;
import com.example.trunganhcar.dto.DriverUpcomingTripResponse;
import com.example.trunganhcar.dto.TripResponse;
import com.example.trunganhcar.service.DriverService;
import com.example.trunganhcar.service.TripService;
import com.example.trunganhcar.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "4. Driver Schedule APIs", description = "Các API Lịch Trình cá nhân của Tài Xế Đang Đăng Nhập (Yêu cầu JWT Bearer Token)")
@RestController
@RequestMapping("/api/v1/driver/my-schedule")
@RequiredArgsConstructor
@SecurityRequirement(name = "Bearer Authentication")
@PreAuthorize("hasAnyRole('DRIVER', 'ADMIN')")
public class DriverScheduleController {

    private final DriverService driverService;
    private final TripService tripService;

    @Operation(summary = "Lấy chuyến sắp khởi hành gần nhất của tài xế đang đăng nhập",
            description = "Lấy chuyến đã xác nhận có giờ đón gần nhất sau thời điểm hiện tại theo giờ Việt Nam. Nếu không có chuyến, HTTP 200 không có trường data.")
    @GetMapping("/next-trip")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<DriverUpcomingTripResponse>> getNextTrip() {
        return ResponseEntity.ok(ApiResponse.success(
                driverService.getNextTrip(SecurityUtils.getCurrentDriverId()).orElse(null)));
    }

    @Operation(
            summary = "Xem số chuyến mỗi ngày trong 15 ngày của tài xế đang đăng nhập",
            description = "Trả về hôm nay và 14 ngày kế tiếp, kèm số chuyến mỗi ngày."
    )
    @GetMapping("/next-15-days")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<List<DriverDailyTripCountDto>>> getNext15DaysTripSummary() {
        Long currentDriverId = SecurityUtils.getCurrentDriverId();
        List<DriverDailyTripCountDto> summary = driverService.getMyScheduleSummaryNext15Days(currentDriverId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @Operation(summary = "Lấy lịch sử chuyến của tài xế đang đăng nhập")
    @GetMapping("/trips/history")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<DriverTripHistoryResponse>> getTripHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                driverService.getTripHistory(SecurityUtils.getCurrentDriverId(), page, size)));
    }

    @Operation(summary = "Lấy chi tiết chuyến đã được giao cho tài xế đang đăng nhập theo mã chuyến")
    @GetMapping("/trips/{code}")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<TripResponse>> getTripDetails(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(
                driverService.getTripDetails(SecurityUtils.getCurrentDriverId(), code)));
    }

    @Operation(summary = "Cập nhật trạng thái, cước và thời gian của chuyến đã được giao")
    @PatchMapping("/trips/{code}")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<TripResponse>> updateTrip(
            @PathVariable String code, @Valid @RequestBody DriverTripUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                tripService.updateAssignedTrip(SecurityUtils.getCurrentDriverId(), code, request)));
    }

    @Operation(
            summary = "Xem chi tiết lịch trình trong hôm nay của tài xế đang đăng nhập",
            description = "Trả về chi tiết các chuyến bận (busy_trips) và các khung giờ còn trống (available_slots) của tài xế trong ngày hôm nay"
    )
    @GetMapping("/today")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<DriverPersonalScheduleResponse>> getTodaySchedule() {
        Long currentDriverId = SecurityUtils.getCurrentDriverId();
        var response = driverService.getMyScheduleToday(currentDriverId);
        return ResponseEntity.ok(ApiResponse.success("Lấy chi tiết lịch trình hôm nay thành công", response));
    }

    @Operation(
            summary = "Xem chi tiết lịch trình theo ngày tùy chọn của tài xế đang đăng nhập",
            description = "Cho phép tài xế xem chi tiết các chuyến bận và khung giờ trống của một ngày cụ thể (định dạng yyyy-MM-dd)"
    )
    @GetMapping("/by-date")
    @PreAuthorize("hasRole('DRIVER')")
    public ResponseEntity<ApiResponse<DriverPersonalScheduleResponse>> getScheduleByDate(
            @Parameter(description = "Ngày cần xem (định dạng yyyy-MM-dd)", example = "2026-11-05")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long currentDriverId = SecurityUtils.getCurrentDriverId();
        var response = driverService.getMyScheduleByDate(currentDriverId, date);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
