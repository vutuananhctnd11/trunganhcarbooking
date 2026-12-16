package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.*;
import com.example.trunganhcar.service.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "4. Driver Management APIs", description = "Các API CRUD quản lý thông tin tài xế và phê duyệt tài khoản tài xế")
@RestController
@RequestMapping("/api/v1/drivers")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;

    @Operation(summary = "Tạo mới tài xế (Chỉ Admin)", description = "Thêm tài xế mới kèm thông tin xe, biển số, kinh nghiệm và chat ID telegram")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DriverResponse>> createDriver(@RequestBody DriverRequest request) {
        if (request.getLicensePlate() != null) {
            request.setLicensePlate(com.example.trunganhcar.util.LicensePlateUtils.formatLicensePlate(request.getLicensePlate()));
        }
        DriverResponse response = driverService.createDriver(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo mới tài xế thành công", response));
    }

    @Operation(summary = "Phê duyệt tài khoản tài xế", description = "Admin phê duyệt tài xế đăng ký mới, chuyển trạng thái sang APPROVED và kích hoạt tài khoản")
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DriverResponse>> approveDriver(@PathVariable Long id) {
        DriverResponse response = driverService.approveDriver(id);
        return ResponseEntity.ok(ApiResponse.success("Phê duyệt tài xế thành công", response));
    }

    @Operation(summary = "Từ chối phê duyệt tài khoản tài xế", description = "Admin từ chối tài xế đăng ký kèm lý do từ chối")
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DriverResponse>> rejectDriver(
            @PathVariable Long id,
            @RequestBody(required = false) DriverRejectRequest request) {
        String reason = request != null ? request.getReason() : null;
        DriverResponse response = driverService.rejectDriver(id, reason);
        return ResponseEntity.ok(ApiResponse.success("Đã từ chối tài xế", response));
    }

    @Operation(summary = "Lấy danh sách tài xế", description = "Xem toàn bộ tài xế trong hệ thống, có thể lọc theo isActive=true/false hoặc approvalStatus (PENDING, APPROVED, REJECTED)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<DriverResponse>>> getAllDrivers(
            @Parameter(description = "Lọc theo trạng thái hoạt động (true/false)")
            @RequestParam(required = false) Boolean isActive,
            @Parameter(description = "Lọc theo trạng thái phê duyệt (PENDING, APPROVED, REJECTED)")
            @RequestParam(required = false) String approvalStatus,
            Authentication authentication) {
        boolean admin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        List<DriverResponse> response = admin
                ? driverService.getAllDrivers(isActive, approvalStatus)
                : driverService.getBookableDrivers(isActive, approvalStatus);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Lấy chi tiết tài xế (Chỉ Admin)", description = "Lấy thông tin tài xế theo ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DriverResponse>> getDriverById(@PathVariable Long id) {
        DriverResponse response = driverService.getDriverById(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Cập nhật tài xế (Chỉ Admin)", description = "Cập nhật thông tin cá nhân, phương tiện, biển số hoặc trạng thái tài xế")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DriverResponse>> updateDriver(
            @PathVariable Long id,
            @RequestBody DriverRequest request) {
        if (request.getLicensePlate() != null) {
            request.setLicensePlate(com.example.trunganhcar.util.LicensePlateUtils.formatLicensePlate(request.getLicensePlate()));
        }
        DriverResponse response = driverService.updateDriver(id, request);
        return ResponseEntity.ok(ApiResponse.success("Cập nhật thông tin tài xế thành công", response));
    }

    @Operation(summary = "Lấy lịch và các chuyến bận của tài xế theo ngày",
            description = "available_slots và busy_trips theo ngày yêu cầu. Khách xem thời gian và tuyến rút gọn. Admin và chính tài xế có thể xem thêm ID chuyến.")
    @GetMapping("/{id}/schedule")
    @PreAuthorize("isAnonymous() or hasRole('ADMIN') or (hasRole('DRIVER') and principal == #id)")
    public ResponseEntity<ApiResponse<DriverScheduleResponse>> getDriverSchedule(
            @Parameter(description = "ID của tài xế", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Ngày cần xem lịch (định dạng yyyy-MM-dd, mặc định hôm nay nếu để trống)", example = "2026-11-19")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication) {
        DriverScheduleResponse response = authentication == null
                ? driverService.getDriverAvailability(id, date)
                : driverService.getDriverSchedule(id, date);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Xem lịch của tất cả tài xế theo ngày")
    @GetMapping("/schedules")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<DriverScheduleResponse>>> getAllDriverSchedules(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(driverService.getAllDriverSchedules(date)));
    }

    @Operation(summary = "Xóa tài xế (Chỉ Admin)", description = "Xóa tài xế khỏi hệ thống theo ID")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDriver(@PathVariable Long id) {
        driverService.deleteDriver(id);
        return ResponseEntity.ok(ApiResponse.success("Xóa tài xế thành công", null));
    }
}
