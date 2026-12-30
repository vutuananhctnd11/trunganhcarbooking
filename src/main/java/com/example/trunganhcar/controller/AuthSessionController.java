package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.ApiResponse;
import com.example.trunganhcar.dto.DriverAuthResponse;
import com.example.trunganhcar.service.AuthSessionService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthSessionController {
    private final AuthSessionService sessions;

    @Operation(summary = "Làm mới phiên đăng nhập của tài xế hoặc quản trị viên", security = {})
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<DriverAuthResponse>> refresh(@RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Làm mới phiên thành công", sessions.refresh(request.refreshToken())));
    }

    @Operation(summary = "Đăng xuất phiên hiện tại", security = {})
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody RefreshTokenRequest request) {
        sessions.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    public record RefreshTokenRequest(String refreshToken) {}
}
