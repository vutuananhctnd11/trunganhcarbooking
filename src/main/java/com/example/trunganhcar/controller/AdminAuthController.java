package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.ApiResponse;
import com.example.trunganhcar.dto.DriverAuthResponse;
import com.example.trunganhcar.dto.DriverLoginRequest;
import com.example.trunganhcar.service.DriverAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "6. Admin Authentication APIs", description = "Các API Đăng Nhập Dành Cho Quản Trị Viên (Admin)")
@RestController
@RequestMapping("/api/v1/auth/admin")
@RequiredArgsConstructor
public class AdminAuthController {

    private final DriverAuthService driverAuthService;

    @Operation(summary = "Đăng nhập Quản trị viên (Admin)", 
               description = "Đăng nhập vào hệ thống quản trị bằng tài khoản Admin (SĐT hoặc username và Mật khẩu)")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<DriverAuthResponse>> loginAdmin(@RequestBody DriverLoginRequest request) {
        DriverAuthResponse response = driverAuthService.loginAdmin(request);
        return ResponseEntity.ok(ApiResponse.success("Đăng nhập Admin thành công", response));
    }

    @Operation(summary = "Đăng nhập nhanh Admin mẫu (Dùng khi test hệ thống)", 
               description = "Đăng nhập tức thì với quyền Admin (SĐT: 0999999999 - pass: admin123)")
    @PostMapping("/demo")
    public ResponseEntity<ApiResponse<DriverAuthResponse>> loginDemoAdmin() {
        DriverAuthResponse response = driverAuthService.loginDemoAdmin();
        return ResponseEntity.ok(ApiResponse.success("Đăng nhập Admin mẫu thành công", response));
    }
}

