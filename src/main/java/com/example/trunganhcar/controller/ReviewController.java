package com.example.trunganhcar.controller;

import com.example.trunganhcar.dto.ApiResponse;
import com.example.trunganhcar.dto.DriverReviewsResponse;
import com.example.trunganhcar.dto.FeaturedReviewResponse;
import com.example.trunganhcar.dto.TripReviewResponse;
import com.example.trunganhcar.enums.Role;
import com.example.trunganhcar.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Reviews", description = "Hiển thị đánh giá chuyến đi và tài xế")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviews;

    @Operation(summary = "Lấy đánh giá theo mã chuyến",
            description = "Trả về review bằng null khi chuyến đi chưa có đánh giá.")
    @GetMapping("/trips/{code}/review")
    public ApiResponse<TripReviewResponse> getTripReview(@PathVariable String code) {
        return ApiResponse.success(reviews.getTripReview(code));
    }

    @Operation(summary = "Lấy hồ sơ, đánh giá nổi bật và danh sách đánh giá của tài xế",
            description = "Trả thông tin tài xế, một đánh giá nổi bật và danh sách phân trang. Trang bắt đầu từ 0, tối đa 50 mục. Số điện thoại khách được che.")
    @GetMapping("/drivers/{driverId}/reviews")
    public ApiResponse<DriverReviewsResponse> getDriverReviews(
            @PathVariable Long driverId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {
        return ApiResponse.success(reviews.getDriverReviews(driverId, page, size,
                canViewInactiveDriver(driverId, authentication)));
    }

    @Operation(summary = "Lấy các đánh giá nổi bật",
            description = "Lấy đánh giá từ 4 đến 5 sao, ưu tiên điểm cao rồi đến đánh giá mới nhất. Có thể lọc theo tài xế.")
    @GetMapping("/reviews/featured")
    public ApiResponse<List<FeaturedReviewResponse>> getFeaturedReviews(
            @RequestParam(required = false) Long driverId,
            @RequestParam(defaultValue = "5") int limit,
            Authentication authentication) {
        return ApiResponse.success(reviews.getFeaturedReviews(driverId, limit,
                driverId != null && canViewInactiveDriver(driverId, authentication)));
    }

    private boolean canViewInactiveDriver(Long driverId, Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> Role.ROLE_ADMIN.name().equals(authority.getAuthority())
                        || (Role.ROLE_DRIVER.name().equals(authority.getAuthority())
                            && driverId.equals(authentication.getPrincipal())));
    }
}
